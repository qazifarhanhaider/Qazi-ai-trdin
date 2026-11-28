package com.example.automation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.example.service.AccessibilityBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

private const val TAG = "KaziScreenCapture"

class KaziScreenCaptureManager(private val context: Context) {

    private val _hasProjectionConsent = MutableStateFlow(false)
    val hasProjectionConsent: StateFlow<Boolean> = _hasProjectionConsent.asStateFlow()

    private var projectionResultCode: Int = Activity.RESULT_CANCELED
    private var projectionDataIntent: Intent? = null
    private var activeProjection: MediaProjection? = null

    fun createConsentIntent(): Intent {
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        return manager.createScreenCaptureIntent()
    }

    fun storeConsent(resultCode: Int, data: Intent?) {
        if (resultCode == Activity.RESULT_OK && data != null) {
            projectionResultCode = resultCode
            projectionDataIntent = data
            _hasProjectionConsent.value = true
        } else {
            clearConsent()
        }
    }

    fun clearConsent() {
        runCatching { activeProjection?.stop() }
        activeProjection = null
        projectionResultCode = Activity.RESULT_CANCELED
        projectionDataIntent = null
        _hasProjectionConsent.value = false
    }

    suspend fun captureCurrentScreen(): Bitmap? {
        // 1. Try MediaProjection if user granted session consent
        val mediaBitmap = captureViaMediaProjection()
        if (mediaBitmap != null) return scaleBitmapForVision(mediaBitmap)

        // 2. Fallback to Android 11+ AccessibilityService screenshot if enabled
        val accService = AccessibilityBridge.activeService
        if (accService != null) {
            val accBitmap = accService.takeAccessibilityScreenshot()
            if (accBitmap != null) return scaleBitmapForVision(accBitmap)
        }
        return null
    }

    private suspend fun captureViaMediaProjection(): Bitmap? = withContext(Dispatchers.IO) {
        val dataIntent = projectionDataIntent ?: return@withContext null
        if (projectionResultCode != Activity.RESULT_OK) return@withContext null

        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = activeProjection ?: runCatching {
            manager.getMediaProjection(projectionResultCode, dataIntent)
        }.getOrNull()?.also { activeProjection = it } ?: return@withContext null

        val metrics = context.resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(720)
        val height = metrics.heightPixels.coerceAtLeast(1280)
        val density = metrics.densityDpi

        val handlerThread = HandlerThread("KaziCaptureThread").apply { start() }
        val handler = Handler(handlerThread.looper)
        val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        var virtualDisplay: VirtualDisplay? = null

        try {
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    _hasProjectionConsent.value = false
                    activeProjection = null
                }
            }, handler)

            virtualDisplay = projection.createVirtualDisplay(
                "KaziScreenCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.surface,
                null,
                handler
            )

            delay(280)
            val image = imageReader.acquireLatestImage() ?: return@withContext null
            try {
                val planes = image.planes
                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val rowPadding = rowStride - pixelStride * width
                val rawBitmap = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888
                )
                rawBitmap.copyPixelsFromBuffer(buffer)
                return@withContext Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
            } finally {
                image.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "MediaProjection frame capture failed", e)
            return@withContext null
        } finally {
            runCatching { virtualDisplay?.release() }
            runCatching { imageReader.close() }
            runCatching { handlerThread.quitSafely() }
        }
    }

    fun scaleBitmapForVision(source: Bitmap, maxDimension: Int = 1280): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (source.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
