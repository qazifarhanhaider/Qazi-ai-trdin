package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.method.ScrollingMovementMethod
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.AssistantPhase
import com.example.core.KaziAppCoordinator
import com.example.voice.VoiceState
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val TAG = "KaziFloatingService"
private const val CHANNEL_ID = "kazi_assistant_overlay_channel"
private const val NOTIFICATION_ID = 7001

class KaziFloatingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var coordinator: KaziAppCoordinator

    private var orbView: View? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var voiceWindowView: View? = null
    private var voiceWindowParams: WindowManager.LayoutParams? = null
    private var highlightView: View? = null
    private var highlightJob: Job? = null

    private var isWindowExpanded = false

    // Overlay UI references
    private var statusLabel: TextView? = null
    private var transcriptLabel: TextView? = null
    private var replyLabel: TextView? = null
    private var visualizerView: OverlayWaveformView? = null
    private var confirmBar: LinearLayout? = null
    private var confirmPromptText: TextView? = null
    private var micButton: Button? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        coordinator = KaziAppCoordinator.getInstance(this)
        createNotificationChannel()
        startForegroundSafely()
        coordinator.setFloatingServiceRunning(true)
        observeCoordinatorState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                coordinator.setFloatingServiceRunning(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_WINDOW -> {
                if (Settings.canDrawOverlays(this)) {
                    ensureOrbAttached()
                    toggleVoiceWindow()
                }
            }
            ACTION_SHOW_OVERLAY, null -> {
                if (Settings.canDrawOverlays(this)) {
                    ensureOrbAttached()
                } else {
                    Log.w(TAG, "SYSTEM_ALERT_WINDOW not granted; keeping notification controls active.")
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val fgsType = if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(NOTIFICATION_ID, notification, fgsType)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_assistant_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_assistant_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, KaziFloatingService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = Intent(this, KaziFloatingService::class.java).apply {
            action = ACTION_TOGGLE_WINDOW
        }
        val togglePending = PendingIntent.getService(
            this,
            2,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Kazi AI Floating Assistant فعال ہے")
            .setContentText("اسکرین پر آئیکن موجود ہے • آواز یا ٹیپ سے گفتگو کریں")
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(0, "Voice Window", togglePending)
            .addAction(0, "بند کریں", stopPending)
            .build()
    }

    private fun ensureOrbAttached() {
        if (orbView != null) return

        val density = resources.displayMetrics.density
        val orbSize = (62 * density).toInt()

        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0B1224"))
                setStroke((2.5f * density).toInt(), Color.parseColor("#00D2FF"))
            }
            elevation = 16f
        }

        val avatar = ImageView(this).apply {
            setImageResource(R.drawable.img_kazi_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            val pad = (6 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        container.addView(avatar, FrameLayout.LayoutParams(orbSize, orbSize))

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            orbSize,
            orbSize,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (24 * density).toInt()
            y = (260 * density).toInt()
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleVoiceWindow()
                    }
                    true
                }
                else -> false
            }
        }

        orbView = container
        orbParams = params
        runCatching { windowManager.addView(container, params) }
            .onFailure { Log.e(TAG, "Failed to attach floating orb", it) }
    }

    private fun toggleVoiceWindow() {
        if (isWindowExpanded) {
            hideVoiceWindow()
        } else {
            showVoiceWindow()
        }
    }

    private fun showVoiceWindow() {
        if (!Settings.canDrawOverlays(this)) return
        if (voiceWindowView != null) {
            voiceWindowView?.visibility = View.VISIBLE
            isWindowExpanded = true
            return
        }

        val density = resources.displayMetrics.density
        val pad = (14 * density).toInt()

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = 22f * density
                setColor(Color.parseColor("#EE0B1224"))
                setStroke((1.5f * density).toInt(), Color.parseColor("#8B5CF6"))
            }
            elevation = 24f
        }

        // Top Header Row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleText = TextView(this).apply {
            text = "Kazi AI • Voice Window"
            setTextColor(Color.parseColor("#00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val openDashboardBtn = Button(this).apply {
            text = "ایپ"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(Color.WHITE)
            background = roundedChipDrawable("#1E293B", density)
            setOnClickListener {
                hideVoiceWindow()
                val launch = Intent(this@KaziFloatingService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
            }
        }
        val minimizeBtn = Button(this).apply {
            text = "—"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.WHITE)
            background = roundedChipDrawable("#1E293B", density)
            setOnClickListener { hideVoiceWindow() }
        }
        val closeIconBtn = Button(this).apply {
            text = "✕"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#FDA4AF"))
            background = roundedChipDrawable("#3B1020", density)
            setOnClickListener {
                coordinator.setFloatingServiceRunning(false)
                stopSelf()
            }
        }
        headerRow.addView(titleText)
        headerRow.addView(openDashboardBtn, chipLayoutParams(density))
        headerRow.addView(minimizeBtn, chipLayoutParams(density))
        headerRow.addView(closeIconBtn, chipLayoutParams(density))
        card.addView(headerRow)

        val statusTv = TextView(this).apply {
            text = "تیار • بولنے کے لیے مائیک دبائیں"
            setTextColor(Color.parseColor("#A0AEC8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, (6 * density).toInt(), 0, (6 * density).toInt())
        }
        statusLabel = statusTv
        card.addView(statusTv)

        val wave = OverlayWaveformView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (42 * density).toInt()
            )
        }
        visualizerView = wave
        card.addView(wave)

        val transcriptTv = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#38BDF8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, (6 * density).toInt(), 0, (2 * density).toInt())
        }
        transcriptLabel = transcriptTv
        card.addView(transcriptTv)

        val replyTv = TextView(this).apply {
            text = coordinator.latestReply.value
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            maxLines = 5
            movementMethod = ScrollingMovementMethod()
            setPadding(0, (4 * density).toInt(), 0, (10 * density).toInt())
        }
        replyLabel = replyTv
        card.addView(replyTv)

        // Pending Confirmation Bar
        val confBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            background = roundedChipDrawable("#1B1438", density)
        }
        val confPrompt = TextView(this).apply {
            setTextColor(Color.parseColor("#FDE68A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        }
        confirmPromptText = confPrompt
        val confButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, (6 * density).toInt(), 0, 0)
        }
        val confirmYesBtn = Button(this).apply {
            text = "جی ہاں، تصدیق کریں"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.BLACK)
            background = roundedChipDrawable("#10B981", density)
            setOnClickListener { coordinator.confirmPendingAction() }
        }
        val confirmNoBtn = Button(this).apply {
            text = "منسوخ"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.WHITE)
            background = roundedChipDrawable("#F43F5E", density)
            setOnClickListener { coordinator.cancelPendingAction() }
        }
        confButtons.addView(confirmYesBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = (6 * density).toInt()
        })
        confButtons.addView(confirmNoBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        confBox.addView(confPrompt)
        confBox.addView(confButtons)
        confirmBar = confBox
        card.addView(confBox, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = (8 * density).toInt() })

        // Bottom Action Controls: Mic | Analyze Screen | Stop
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val micBtn = Button(this).apply {
            text = "🎙 سنیں"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(Color.BLACK)
            background = roundedChipDrawable("#00D2FF", density)
            setOnClickListener { coordinator.voiceEngine.interruptAndListen() }
        }
        micButton = micBtn
        val analyzeBtn = Button(this).apply {
            text = "👁 اسکرین"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(Color.WHITE)
            background = roundedChipDrawable("#8B5CF6", density)
            setOnClickListener { coordinator.triggerScreenAnalysis() }
        }
        val stopBtn = Button(this).apply {
            text = "⏹ Stop"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(Color.WHITE)
            background = roundedChipDrawable("#F43F5E", density)
            setOnClickListener { coordinator.voiceEngine.stopAllVoice() }
        }
        controlsRow.addView(micBtn, LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f).apply {
            marginEnd = (6 * density).toInt()
        })
        controlsRow.addView(analyzeBtn, LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f).apply {
            marginEnd = (6 * density).toInt()
        })
        controlsRow.addView(stopBtn, LinearLayout.LayoutParams(0, (44 * density).toInt(), 0.85f))
        card.addView(controlsRow)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val winWidth = (resources.displayMetrics.widthPixels * 0.90f).toInt()
        val params = WindowManager.LayoutParams(
            winWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        voiceWindowView = card
        voiceWindowParams = params
        isWindowExpanded = true
        runCatching { windowManager.addView(card, params) }
            .onFailure { Log.e(TAG, "Failed to attach floating voice window", it) }
    }

    private fun hideVoiceWindow() {
        voiceWindowView?.visibility = View.GONE
        isWindowExpanded = false
    }

    private fun observeCoordinatorState() {
        serviceScope.launch {
            coordinator.voiceEngine.voiceState.collectLatest { vState ->
                statusLabel?.text = when (vState) {
                    VoiceState.IDLE -> "تیار • بولنے کے لیے مائیک دبائیں"
                    VoiceState.WAKE_LISTENING -> "Wake Word فعال ('Kazi AI' بولیں)"
                    VoiceState.COMMAND_LISTENING -> "سن رہا ہوں... ابھی بولیں"
                    VoiceState.SPEAKING -> "جواب بول رہا ہوں..."
                }
                micButton?.text = if (vState == VoiceState.COMMAND_LISTENING) "🎙 سن رہا ہے" else "🎙 سنیں"
            }
        }
        serviceScope.launch {
            coordinator.voiceEngine.normalizedRms.collectLatest { rms ->
                visualizerView?.updateLevel(rms)
            }
        }
        serviceScope.launch {
            coordinator.voiceEngine.partialTranscript.collectLatest { partial ->
                if (partial.isNotBlank()) {
                    transcriptLabel?.text = "\"$partial\""
                }
            }
        }
        serviceScope.launch {
            coordinator.latestTranscript.collectLatest { txt ->
                if (txt.isNotBlank()) transcriptLabel?.text = "آپ: $txt"
            }
        }
        serviceScope.launch {
            coordinator.latestReply.collectLatest { reply ->
                replyLabel?.text = reply
            }
        }
        serviceScope.launch {
            coordinator.assistantPhase.collectLatest { phase ->
                when (phase) {
                    AssistantPhase.Thinking -> statusLabel?.text = "Kazi AI سوچ رہا ہے..."
                    AssistantPhase.AnalyzingScreen -> statusLabel?.text = "اسکرین کا تجزیہ جاری ہے..."
                    AssistantPhase.AnalyzingChart -> statusLabel?.text = "ٹریڈنگ چارٹ کا تجزیہ جاری ہے..."
                    is AssistantPhase.Error -> statusLabel?.text = "خرابی: ${phase.message}"
                    AssistantPhase.Idle -> Unit
                }
            }
        }
        serviceScope.launch {
            coordinator.pendingConfirmation.collectLatest { pending ->
                if (pending != null) {
                    confirmBar?.visibility = View.VISIBLE
                    confirmPromptText?.text = pending.promptUrdu
                } else {
                    confirmBar?.visibility = View.GONE
                }
            }
        }
        serviceScope.launch {
            AccessibilityBridge.highlightBounds.collectLatest { rect ->
                if (rect != null && Settings.canDrawOverlays(this@KaziFloatingService)) {
                    showScreenHighlight(rect)
                }
            }
        }
    }

    private fun showScreenHighlight(rect: Rect) {
        highlightJob?.cancel()
        removeHighlightView()

        val density = resources.displayMetrics.density
        val box = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2200D2FF"))
                setStroke((3 * density).toInt(), Color.parseColor("#00D2FF"))
                cornerRadius = 10f * density
            }
        }
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            rect.width().coerceAtLeast(48),
            rect.height().coerceAtLeast(48),
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = rect.left
            y = rect.top
        }
        highlightView = box
        runCatching { windowManager.addView(box, params) }

        highlightJob = serviceScope.launch {
            delay(4000L)
            removeHighlightView()
            AccessibilityBridge.setHighlightBounds(null)
        }
    }

    private fun removeHighlightView() {
        highlightView?.let { runCatching { windowManager.removeView(it) } }
        highlightView = null
    }

    private fun roundedChipDrawable(hexColor: String, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = 12f * density
            setColor(Color.parseColor(hexColor))
        }
    }

    private fun chipLayoutParams(density: Float): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams((42 * density).toInt(), (32 * density).toInt()).apply {
            marginStart = (4 * density).toInt()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        coordinator.setFloatingServiceRunning(false)
        orbView?.let { runCatching { windowManager.removeView(it) } }
        voiceWindowView?.let { runCatching { windowManager.removeView(it) } }
        removeHighlightView()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_SHOW_OVERLAY = "com.example.action.SHOW_OVERLAY"
        const val ACTION_TOGGLE_WINDOW = "com.example.action.TOGGLE_WINDOW"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"
    }
}

private class OverlayWaveformView(context: Context) : View(context) {
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00D2FF")
        strokeCap = Paint.Cap.ROUND
    }
    private val barHeights = FloatArray(18) { 0.15f }

    fun updateLevel(level: Float) {
        for (i in 0 until barHeights.size - 1) {
            barHeights[i] = barHeights[i + 1]
        }
        barHeights[barHeights.lastIndex] = level.coerceIn(0.12f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val count = barHeights.size
        val step = w / count
        barPaint.strokeWidth = step * 0.48f
        val centerY = h / 2f

        for (i in 0 until count) {
            val x = step * i + step / 2f
            val halfH = (h * 0.42f) * barHeights[i]
            barPaint.color = if (i % 2 == 0) Color.parseColor("#00D2FF") else Color.parseColor("#A855F7")
            canvas.drawLine(x, centerY - halfH, x, centerY + halfH, barPaint)
        }
    }
}
