package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.core.PrivacyRedactor
import java.util.ArrayDeque
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "KaziAccessibility"

data class ScreenNodeInfo(
    val text: String,
    val contentDescription: String,
    val viewId: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val bounds: Rect
)

data class ScreenSnapshot(
    val packageName: String,
    val timestamp: Long,
    val summaryText: String,
    val nodes: List<ScreenNodeInfo>,
    val isSensitiveAppBlocked: Boolean = false
)

object AccessibilityBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentPackage = MutableStateFlow("com.example")
    val currentPackage: StateFlow<String> = _currentPackage.asStateFlow()

    private val _latestSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
    val latestSnapshot: StateFlow<ScreenSnapshot?> = _latestSnapshot.asStateFlow()

    private val _highlightBounds = MutableStateFlow<Rect?>(null)
    val highlightBounds: StateFlow<Rect?> = _highlightBounds.asStateFlow()

    @Volatile
    var activeService: KaziAccessibilityService? = null
        internal set

    internal fun updateConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    internal fun updatePackage(pkg: String) {
        if (pkg.isNotBlank()) _currentPackage.value = pkg
    }

    internal fun updateSnapshot(snapshot: ScreenSnapshot) {
        _latestSnapshot.value = snapshot
    }

    fun setHighlightBounds(rect: Rect?) {
        _highlightBounds.value = rect
    }
}

class KaziAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.activeService = this
        AccessibilityBridge.updateConnected(true)
        Log.i(TAG, "KaziAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            AccessibilityBridge.updatePackage(pkg)
        }
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event?.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            captureScreenHierarchy(redactSensitive = true)
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "KaziAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (AccessibilityBridge.activeService === this) {
            AccessibilityBridge.activeService = null
        }
        AccessibilityBridge.updateConnected(false)
    }

    fun captureScreenHierarchy(redactSensitive: Boolean = true): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        if (redactSensitive && PrivacyRedactor.isSensitivePackage(pkg)) {
            val blocked = ScreenSnapshot(
                packageName = pkg,
                timestamp = System.currentTimeMillis(),
                summaryText = "[حساس بینکنگ یا پاس ورڈ ایپ کا مواد پرائیویسی کی وجہ سے چھپایا گیا ہے]",
                nodes = emptyList(),
                isSensitiveAppBlocked = true
            )
            AccessibilityBridge.updateSnapshot(blocked)
            return blocked
        }

        val collected = mutableListOf<ScreenNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 120) {
            val node = queue.removeFirst()
            visited++
            val isPassword = node.isPassword
            val rawText = if (isPassword && redactSensitive) "[PASSWORD_HIDDEN]" else node.text?.toString().orEmpty()
            val rawDesc = if (isPassword && redactSensitive) "" else node.contentDescription?.toString().orEmpty()
            val cleanText = PrivacyRedactor.redactSensitiveText(rawText, redactSensitive)
            val cleanDesc = PrivacyRedactor.redactSensitiveText(rawDesc, redactSensitive)

            if (cleanText.isNotBlank() || cleanDesc.isNotBlank() || node.isEditable) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                collected.add(
                    ScreenNodeInfo(
                        text = cleanText,
                        contentDescription = cleanDesc,
                        viewId = node.viewIdResourceName.orEmpty(),
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        bounds = rect
                    )
                )
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val summary = collected.take(45).joinToString("\n") { item ->
            val label = listOf(item.text, item.contentDescription).filter { it.isNotBlank() }.joinToString(" | ")
            val tags = buildList {
                if (item.isClickable) add("clickable")
                if (item.isEditable) add("editable")
            }.joinToString(",")
            if (tags.isNotBlank()) "[$tags] $label" else label
        }

        val snapshot = ScreenSnapshot(
            packageName = pkg,
            timestamp = System.currentTimeMillis(),
            summaryText = summary,
            nodes = collected,
            isSensitiveAppBlocked = false
        )
        AccessibilityBridge.updateSnapshot(snapshot)
        return snapshot
    }

    fun findBoundsByText(query: String): Rect? {
        if (query.isBlank()) return null
        val snapshot = captureScreenHierarchy(redactSensitive = true) ?: return null
        val lower = query.trim().lowercase()
        val match = snapshot.nodes.firstOrNull { node ->
            node.text.lowercase().contains(lower) || node.contentDescription.lowercase().contains(lower)
        }
        if (match != null) {
            AccessibilityBridge.setHighlightBounds(match.bounds)
        }
        return match?.bounds
    }

    fun clickNodeByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val lower = query.trim().lowercase()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val text = node.text?.toString().orEmpty().lowercase()
            val desc = node.contentDescription?.toString().orEmpty().lowercase()
            if ((text.contains(lower) || desc.contains(lower)) && (text.isNotBlank() || desc.isNotBlank())) {
                var clickableTarget: AccessibilityNodeInfo? = node
                while (clickableTarget != null && !clickableTarget.isClickable) {
                    clickableTarget = clickableTarget.parent
                }
                if (clickableTarget != null && clickableTarget.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
                // Fallback tap gesture on node bounds
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    return tapCoordinate(rect.exactCenterX(), rect.exactCenterY())
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    fun typeText(text: String, targetHint: String? = null): Boolean {
        val root = rootInActiveWindow ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var fallbackEditable: AccessibilityNodeInfo? = null
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable) {
                if (fallbackEditable == null) fallbackEditable = node
                val hint = node.hintText?.toString().orEmpty().lowercase()
                val existing = node.text?.toString().orEmpty().lowercase()
                val matchesHint = targetHint.isNullOrBlank() ||
                    hint.contains(targetHint.lowercase()) ||
                    existing.contains(targetHint.lowercase()) ||
                    node.isFocused
                if (matchesHint) {
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                    }
                    node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                    if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                        return true
                    }
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return fallbackEditable?.let { node ->
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } ?: false
    }

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isScrollable) {
                val action = if (forward) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }
                if (node.performAction(action)) return true
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return swipeVertical(forward)
    }

    private fun tapCoordinate(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun swipeVertical(scrollDown: Boolean): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY = if (scrollDown) dm.heightPixels * 0.72f else dm.heightPixels * 0.28f
        val endY = if (scrollDown) dm.heightPixels * 0.28f else dm.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    suspend fun takeAccessibilityScreenshot(): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hwBuffer = screenshot.hardwareBuffer
                        val colorSpace = screenshot.colorSpace
                        val bmp = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false)
                        hwBuffer.close()
                        if (cont.isActive) cont.resume(bmp)
                    }

                    override fun onFailure(errorCode: Int) {
                        Log.w(TAG, "takeScreenshot failed with errorCode=$errorCode")
                        if (cont.isActive) cont.resume(null)
                    }
                }
            )
        }
    }
}
