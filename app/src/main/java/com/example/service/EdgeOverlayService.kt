package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.content.res.ColorStateList
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.EdgeFlowRepository
import com.example.data.EdgePanelSettings
import com.example.data.PanelShortcutEntity
import com.example.data.SavedClipEntity
import com.example.data.SettingsRepository
import android.hardware.camera2.CameraManager
import com.example.ui.screens.findTorchCameraId
import com.example.ui.theme.PanelGlassStyle
import com.example.util.MediaUtils
import com.example.util.OfflineCalculator
import com.example.util.OfflineGifEncoder
import com.example.util.copyFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class EdgeOverlayService : Service() {

    companion object {
        const val ACTION_START_OR_REFRESH = "com.example.edgeflow.ACTION_START_OR_REFRESH"
        const val ACTION_STOP = "com.example.edgeflow.ACTION_STOP"
        const val ACTION_PROJECTION_READY = "com.example.edgeflow.ACTION_PROJECTION_READY"
        const val ACTION_PROJECTION_CANCELLED = "com.example.edgeflow.ACTION_PROJECTION_CANCELLED"

        const val EXTRA_OPEN_TOOL = "extra_open_tool"
        const val EXTRA_EDIT_IMAGE_PATH = "extra_edit_image_path"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_PENDING_ACTION = "extra_pending_action"

        private const val CHANNEL_ID = "edgeflow_overlay_channel"
        private const val NOTIFICATION_ID = 4102

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startOrRefresh(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, EdgeOverlayService::class.java).apply {
                action = ACTION_START_OR_REFRESH
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, EdgeOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun deliverProjectionResult(
            context: Context,
            resultCode: Int,
            data: Intent,
            pendingAction: String?,
        ) {
            val intent = Intent(context, EdgeOverlayService::class.java).apply {
                action = ACTION_PROJECTION_READY
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_PENDING_ACTION, pendingAction)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun notifyProjectionCancelled(context: Context) {
            val intent = Intent(context, EdgeOverlayService::class.java).apply {
                action = ACTION_PROJECTION_CANCELLED
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var db: AppDatabase

    private var handleView: View? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var activeHandlePill: View? = null
    private var panelScrimView: View? = null
    private var panelRoot: View? = null
    private var isPanelShowing = false
    private var isAdjustCardOpen = false
    private var isDraggingAdjustSlider = false
    private var activePanelCard: LinearLayout? = null
    private var activePanelScroll: ScrollView? = null
    private var activePanelBg: GradientDrawable? = null
    private var activePanelCardLp: LinearLayout.LayoutParams? = null
    private val activePanelIconViews = mutableListOf<ImageView>()
    private val activePanelLabelViews = mutableListOf<TextView>()
    private var activeDividerView: View? = null
    private var activeAdjustCard: View? = null
    private var activeAdjustBtn: FrameLayout? = null
    private var activeAdjustIconView: ImageView? = null
    private var activeSettingsBtn: FrameLayout? = null
    private var activeTorchBtn: FrameLayout? = null
    private var activeTorchIconView: ImageView? = null
    private var isTorchOn = false
    private var torchCameraId: String? = null
    private var cameraManager: CameraManager? = null
    private var torchCallback: CameraManager.TorchCallback? = null
    private var floatingCalcView: View? = null

    private var smartSelectView: FloatingSmartSelectView? = null
    private var activeFrozenBitmap: Bitmap? = null
    private var pendingScreenCropRect: RectF? = null
    private var pendingUiCropRect: RectF? = null
    private var activeToastView: View? = null
    private val pinnedWindowViews = mutableListOf<View>()

    private var activeMediaProjection: MediaProjection? = null

    private var currentSettings: EdgePanelSettings = EdgePanelSettings()
    private var currentShortcuts: List<PanelShortcutEntity> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsRepo = SettingsRepository(applicationContext)
        db = AppDatabase.getInstance(applicationContext)
        currentSettings = settingsRepo.settings.value

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        torchCameraId = findTorchCameraId(this)
        torchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchCameraId) {
                    isTorchOn = enabled
                    mainHandler.post { updateTorchButtonVisual() }
                }
            }
        }
        torchCallback?.let { cb -> runCatching { cameraManager?.registerTorchCallback(cb, mainHandler) } }

        createNotificationChannel()
        startForegroundSafely(includeMediaProjection = false)
        _isRunning.value = true

        serviceScope.launch {
            currentShortcuts = db.panelShortcutDao().observeAll().first()
            attachOrUpdateHandle()
            launch {
                db.panelShortcutDao().observeAll().collect { list ->
                    currentShortcuts = list
                    if (isPanelShowing) {
                        dismissPanel(immediate = true)
                        showPanel()
                    }
                }
            }
            launch {
                settingsRepo.settings.collect { s ->
                    currentSettings = s
                    if (!isDraggingAdjustSlider) {
                        if (isPanelShowing && isAdjustCardOpen) {
                            applyLivePanelAppearance(s)
                            updateHandlePillAppearance(s)
                        } else {
                            attachOrUpdateHandle()
                            if (isPanelShowing) {
                                dismissPanel(immediate = true)
                                showPanel()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PROJECTION_READY -> {
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                @Suppress("DEPRECATION")
                val data = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                val actionName = intent.getStringExtra(EXTRA_PENDING_ACTION)
                val action = actionName?.let { runCatching { SmartSelectAction.valueOf(it) }.getOrNull() }
                if (data != null && action != null) {
                    runCatching { startForegroundSafely(includeMediaProjection = true) }
                    val crop = pendingScreenCropRect ?: RectF(0.10f, 0.22f, 0.90f, 0.72f)
                    captureRealScreenAndRun(code, data, action, crop)
                }
            }
            ACTION_PROJECTION_CANCELLED -> {
                showSmartSelectOverlayOnScreen(restoreRect = pendingUiCropRect)
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundSafely(includeMediaProjection = false)
                currentSettings = settingsRepo.settings.value
                attachOrUpdateHandle()
                _isRunning.value = true
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        torchCallback?.let { cb -> runCatching { cameraManager?.unregisterTorchCallback(cb) } }
        torchCallback = null
        dismissFloatingCalculator()
        releaseProjection()
        dismissSmartSelect()
        dismissPanel(immediate = true)
        removeHandle()
        pinnedWindowViews.toList().forEach { v -> runCatching { windowManager.removeView(v) } }
        pinnedWindowViews.clear()
        activeToastView?.let { v -> runCatching { windowManager.removeView(v) } }
        activeToastView = null
        serviceScope.cancel()
    }

    private fun startForegroundSafely(includeMediaProjection: Boolean) {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (includeMediaProjection) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && includeMediaProjection) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Lcu Edge Home Screen Panel",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps your offline Edge Panel and Smart Select smooth over the Home Screen"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPi = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, EdgeOverlayService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val copy = copyFor(currentSettings.languageCode)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_edge_status)
            .setContentTitle(copy.overlayActiveTitle)
            .setContentText(copy.overlayActiveDesc)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Open", openPi)
            .addAction(0, copy.stopOverlay, stopPi)
            .build()
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).roundToInt()

    private fun attachOrUpdateHandle() {
        if (!Settings.canDrawOverlays(this)) return
        val metrics = resources.displayMetrics
        val screenH = metrics.heightPixels
        val glass = PanelGlassStyle.fromId(currentSettings.glassStyleId)

        val handleH = (screenH * currentSettings.handleHeightFraction).roundToInt().coerceIn(dp(84f), dp(220f))
        val touchW = dp(24f)
        val visualW = dp(currentSettings.handleThicknessDp.coerceIn(4f, 12f))
        val yOffset = (screenH * (currentSettings.handleVerticalBias * 0.72f)).roundToInt()
        val gravity = (if (currentSettings.panelOnRight) Gravity.END else Gravity.START) or Gravity.TOP

        val params = WindowManager.LayoutParams(
            touchW,
            handleH,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            this.x = 0
            this.y = yOffset
        }

        val container = FrameLayout(this)
        val pill = View(this).apply {
            val fill = withAlpha(glass.handleColor.toArgb(), currentSettings.handleOpacity)
            val stroke = withAlpha(glass.borderColor.toArgb(), 0.80f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f).toFloat()
                setColor(fill)
                setStroke(dp(1f).coerceAtLeast(1), stroke)
            }
            elevation = dp(4f).toFloat()
        }
        container.addView(
            pill,
            FrameLayout.LayoutParams(visualW, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                this.gravity = if (currentSettings.panelOnRight) Gravity.END else Gravity.START
                setMargins(dp(2f), 0, dp(2f), 0)
            },
        )

        var downX = 0f
        var downY = 0f
        var startWinY = 0
        var draggedVert = false
        var opened = false

        container.setOnTouchListener { v, event ->
            val p = handleParams ?: params
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startWinY = p.y
                    draggedVert = false
                    opened = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val openThreshold = dp(20f)
                    val swipeInward = if (currentSettings.panelOnRight) dx < -openThreshold else dx > openThreshold
                    if (!opened && swipeInward && abs(dx) > abs(dy) * 0.7f) {
                        opened = true
                        if (currentSettings.hapticEnabled) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showPanel()
                        true
                    } else if (abs(dy) > dp(24f) && abs(dy) > abs(dx) * 1.4f) {
                        draggedVert = true
                        val maxY = (screenH - handleH - dp(60f)).coerceAtLeast(dp(40f))
                        p.y = (startWinY + dy.roundToInt()).coerceIn(dp(40f), maxY)
                        runCatching { windowManager.updateViewLayout(v, p) }
                        true
                    } else {
                        true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (draggedVert) {
                        val bias = ((p.y.toFloat() / screenH.coerceAtLeast(1)) / 0.72f).coerceIn(0.05f, 0.90f)
                        settingsRepo.update { it.copy(handleVerticalBias = bias) }
                    } else if (!opened && abs(event.rawX - downX) < dp(16f) && abs(event.rawY - downY) < dp(16f)) {
                        if (currentSettings.hapticEnabled) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        showPanel()
                    }
                    true
                }
                else -> false
            }
        }

        removeHandle()
        runCatching {
            windowManager.addView(container, params)
            handleView = container
            handleParams = params
            activeHandlePill = pill
            if (isPanelShowing || smartSelectView != null) {
                container.visibility = View.INVISIBLE
            }
        }
    }

    private fun removeHandle() {
        handleView?.let { v -> runCatching { windowManager.removeView(v) } }
        handleView = null
        handleParams = null
        activeHandlePill = null
    }

    private fun showPanel() {
        if (isPanelShowing || smartSelectView != null || !Settings.canDrawOverlays(this)) return
        isPanelShowing = true
        handleView?.visibility = View.INVISIBLE

        val glass = PanelGlassStyle.fromId(currentSettings.glassStyleId)
        val onRight = currentSettings.panelOnRight
        val copy = copyFor(currentSettings.languageCode)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(38, 0, 0, 0))
            alpha = 0f
        }

        var scrimDownX = 0f
        root.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { scrimDownX = ev.rawX; true }
                MotionEvent.ACTION_UP -> {
                    val dx = ev.rawX - scrimDownX
                    val swipedOut = if (onRight) dx > dp(32f) else dx < -dp(32f)
                    if (isAdjustCardOpen && !swipedOut && abs(dx) < dp(24f)) {
                        toggleAdjustCard(root, glass, copy, forceClose = true)
                    } else if (swipedOut || abs(dx) < dp(24f)) {
                        dismissPanel()
                    }
                    true
                }
                else -> true
            }
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        val controlsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val torchBtn = buildFloatingTorchButton(glass) {
            toggleTorchFromOverlay()
        }
        val adjustBtn = buildFloatingAdjustButton(glass) {
            toggleAdjustCard(root, glass, copy)
        }
        val settingsBtn = buildFloatingSettingsButton(glass) { openAppTool("settings") }
        activeTorchBtn = torchBtn
        activeAdjustBtn = adjustBtn
        activeSettingsBtn = settingsBtn
        updateTorchButtonVisual()

        controlsCol.addView(
            torchBtn,
            LinearLayout.LayoutParams(dp(48f), dp(48f)).apply {
                bottomMargin = dp(10f)
            },
        )
        controlsCol.addView(
            adjustBtn,
            LinearLayout.LayoutParams(dp(48f), dp(48f)).apply {
                bottomMargin = dp(10f)
            },
        )
        controlsCol.addView(
            settingsBtn,
            LinearLayout.LayoutParams(dp(48f), dp(48f)).apply {
                bottomMargin = dp(12f)
            },
        )

        val card = buildFrostedPanelCard(glass, copy)

        val controlsLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            if (onRight) rightMargin = dp(10f) else leftMargin = dp(10f)
        }
        val cardLp = LinearLayout.LayoutParams(
            dp(currentSettings.panelWidthDp.coerceIn(78f, 150f)),
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        activePanelCardLp = cardLp
        if (onRight) {
            row.addView(controlsCol, controlsLp)
            row.addView(card, cardLp)
        } else {
            row.addView(card, cardLp)
            row.addView(controlsCol, controlsLp)
        }

        val rowLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = (if (onRight) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            topMargin = dp(36f)
            bottomMargin = dp(44f)
            if (onRight) rightMargin = dp(10f) else leftMargin = dp(10f)
        }
        root.addView(row, rowLp)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        )

        runCatching {
            windowManager.addView(root, params)
            panelRoot = root
            panelScrimView = row
            val startTx = if (onRight) dp(150f).toFloat() else -dp(150f).toFloat()
            row.translationX = startTx
            root.animate().alpha(1f).setDuration(190L).start()
            row.animate()
                .translationX(0f)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(0.75f))
                .start()
        }
    }

    private fun dismissPanel(immediate: Boolean = false) {
        val root = panelRoot ?: run {
            isPanelShowing = false
            isAdjustCardOpen = false
            isDraggingAdjustSlider = false
            clearPanelReferences()
            if (smartSelectView == null) handleView?.visibility = View.VISIBLE
            return
        }
        val row = panelScrimView
        val onRight = currentSettings.panelOnRight
        isPanelShowing = false
        isAdjustCardOpen = false
        isDraggingAdjustSlider = false
        panelRoot = null
        panelScrimView = null
        clearPanelReferences()

        if (immediate || row == null) {
            runCatching { windowManager.removeView(root) }
            if (smartSelectView == null) handleView?.visibility = View.VISIBLE
            return
        }

        val endTx = if (onRight) dp(160f).toFloat() else -dp(160f).toFloat()
        row.animate().translationX(endTx).setDuration(170L).setInterpolator(DecelerateInterpolator()).start()
        root.animate().alpha(0f).setDuration(170L).withEndAction {
            runCatching { windowManager.removeView(root) }
            if (smartSelectView == null) handleView?.visibility = View.VISIBLE
        }.start()
    }

    private fun clearPanelReferences() {
        activePanelCard = null
        activePanelScroll = null
        activePanelBg = null
        activePanelCardLp = null
        activePanelIconViews.clear()
        activePanelLabelViews.clear()
        activeDividerView = null
        activeAdjustCard = null
        activeAdjustBtn = null
        activeAdjustIconView = null
        activeSettingsBtn = null
        activeTorchBtn = null
        activeTorchIconView = null
    }

    /**
     * Opens Smart Select directly on top of the mobile screen (never switches to MainActivity!).
     * On Android 11+ with Instant Capture enabled, snaps a single silent still frame BEFORE
     * showing the frame so Save / Copy / Pin / Share / Edit / GIF run instantly with NO
     * video-recording permission popup ever!
     */
    private fun showSmartSelectOverlayOnScreen(
        restoreRect: RectF? = null,
        skipAutoSnap: Boolean = false,
    ) {
        if (smartSelectView != null || !Settings.canDrawOverlays(this)) return
        dismissPanel(immediate = true)
        handleView?.visibility = View.INVISIBLE

        val accService = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            EdgeScreenshotAccessibilityService.instance
        } else {
            null
        }

        if (!skipAutoSnap && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && accService != null) {
            pinnedWindowViews.forEach { it.visibility = View.INVISIBLE }
            mainHandler.postDelayed({
                accService.captureScreen { snapped ->
                    pinnedWindowViews.forEach { it.visibility = View.VISIBLE }
                    floatingCalcView?.visibility = View.VISIBLE
                    attachSmartSelectWindow(restoreRect = restoreRect, frozenBitmap = snapped)
                }
            }, 180L)
            return
        }

        attachSmartSelectWindow(restoreRect = restoreRect, frozenBitmap = null)
    }

    private fun attachSmartSelectWindow(
        restoreRect: RectF?,
        frozenBitmap: Bitmap?,
    ) {
        if (smartSelectView != null || !Settings.canDrawOverlays(this)) {
            return
        }
        activeFrozenBitmap = frozenBitmap

        val copy = copyFor(currentSettings.languageCode)
        val view = FloatingSmartSelectView(
            context = this,
            copy = copy,
            frozenBitmap = frozenBitmap,
            onAction = { action, uiRect ->
                val (sw, sh) = realDisplaySize()
                val screenRect = smartSelectView?.getScreenCropRect(sw, sh) ?: uiRect
                pendingUiCropRect = uiRect
                pendingScreenCropRect = screenRect

                // Fast zero-popup path #1: already-captured frozen real screen frame!
                val frozen = activeFrozenBitmap
                if (frozen != null && !frozen.isRecycled) {
                    val viewW = smartSelectView?.width?.toFloat()?.takeIf { it > 1f } ?: sw.toFloat()
                    val viewH = smartSelectView?.height?.toFloat()?.takeIf { it > 1f } ?: sh.toFloat()
                    val cropped = MediaUtils.cropBitmapMatchingCenterCrop(
                        source = frozen,
                        containerWidth = viewW,
                        containerHeight = viewH,
                        normLeft = uiRect.left,
                        normTop = uiRect.top,
                        normRight = uiRect.right,
                        normBottom = uiRect.bottom,
                    )
                    dismissSmartSelect()
                    executeSmartSelectAction(action, cropped)
                    return@FloatingSmartSelectView
                }

                // Fast zero-popup path #2: AccessibilityService silent screenshot on demand (API 30+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val acc = EdgeScreenshotAccessibilityService.instance
                    if (acc != null) {
                        detachAllTransientOverlaysForCapture()
                        mainHandler.postDelayed({
                            acc.captureScreen { snapped ->
                                pinnedWindowViews.forEach { it.visibility = View.VISIBLE }
                                floatingCalcView?.visibility = View.VISIBLE
                                if (snapped != null) {
                                    val cropped = MediaUtils.cropBitmapSafely(
                                        snapped,
                                        screenRect.left,
                                        screenRect.top,
                                        screenRect.right,
                                        screenRect.bottom,
                                    )
                                    if (cropped !== snapped) snapped.recycle()
                                    if (!MediaUtils.isUnrenderedOrBlack(cropped)) {
                                        executeSmartSelectAction(action, cropped)
                                    } else {
                                        cropped.recycle()
                                        showSmartSelectOverlayOnScreen(restoreRect = pendingUiCropRect, skipAutoSnap = true)
                                        showFloatingToast(copy.captureFailed)
                                    }
                                } else {
                                    showSmartSelectOverlayOnScreen(restoreRect = pendingUiCropRect, skipAutoSnap = true)
                                    showFloatingToast(copy.captureFailed)
                                }
                            }
                        }, 180L)
                        return@FloatingSmartSelectView
                    }

                    // Do NOT ambush user with the video-recording dialog — offer clean one-time setup!
                    smartSelectView?.showInstantCaptureSetupCard(
                        onOpenSettings = {
                            dismissSmartSelect()
                            runCatching {
                                startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        },
                        onCaptureOnce = {
                            detachAllTransientOverlaysForCapture()
                            ScreenCaptureActivity.launch(this, action.name)
                        },
                    )
                    return@FloatingSmartSelectView
                }

                // Android < 11 fallback (no takeScreenshot API exists below API 30)
                detachAllTransientOverlaysForCapture()
                ScreenCaptureActivity.launch(this, action.name)
            },
            onDismiss = {
                pendingUiCropRect = null
                pendingScreenCropRect = null
                dismissSmartSelect()
            },
        ).apply {
            alpha = 0f
            restoreRect?.let { setCropRect(it) }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(view, params)
            smartSelectView = view
            view.animate().alpha(1f).setDuration(170L).start()
        }
    }

    private fun detachAllTransientOverlaysForCapture() {
        smartSelectView?.let { v -> runCatching { windowManager.removeView(v) } }
        smartSelectView = null
        activeFrozenBitmap = null
        activeToastView?.let { v -> runCatching { windowManager.removeView(v) } }
        activeToastView = null
        handleView?.visibility = View.INVISIBLE
        floatingCalcView?.visibility = View.INVISIBLE
        pinnedWindowViews.forEach { it.visibility = View.INVISIBLE }
    }

    private fun dismissSmartSelect() {
        val view = smartSelectView
        smartSelectView = null
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
        activeFrozenBitmap = null
        handleView?.visibility = View.VISIBLE
    }

    private fun realDisplaySize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(360) to bounds.height().coerceAtLeast(640)
        } else {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels.coerceAtLeast(360) to dm.heightPixels.coerceAtLeast(640)
        }
    }

    private fun captureRealScreenAndRun(
        resultCode: Int,
        resultData: Intent,
        action: SmartSelectAction,
        cropRect: RectF,
    ) {
        val copy = copyFor(currentSettings.languageCode)
        // Ensure zero overlays remain attached while the system compositor mirrors the real screen
        detachAllTransientOverlaysForCapture()

        fun restoreOverlaysAfterCapture(reopenSmartSelect: Boolean) {
            pinnedWindowViews.forEach { it.visibility = View.VISIBLE }
            floatingCalcView?.visibility = View.VISIBLE
            if (reopenSmartSelect) {
                showSmartSelectOverlayOnScreen(restoreRect = pendingUiCropRect)
            } else {
                handleView?.visibility = View.VISIBLE
            }
        }

        mainHandler.postDelayed({
            val captureThread = android.os.HandlerThread("EdgeFlowCapture").apply { start() }
            val captureHandler = Handler(captureThread.looper)
            val finished = java.util.concurrent.atomic.AtomicBoolean(false)
            val frameAttempts = java.util.concurrent.atomic.AtomicInteger(0)

            var virtualDisplay: VirtualDisplay? = null
            var imageReader: ImageReader? = null

            fun cleanupCapture() {
                runCatching { imageReader?.setOnImageAvailableListener(null, null) }
                runCatching { virtualDisplay?.release() }
                runCatching { imageReader?.close() }
                virtualDisplay = null
                imageReader = null
                releaseProjection()
                runCatching { captureThread.quitSafely() }
            }

            fun finishWithBitmap(validBitmap: Bitmap?) {
                if (!finished.compareAndSet(false, true)) {
                    validBitmap?.recycle()
                    return
                }
                cleanupCapture()

                mainHandler.post {
                    if (validBitmap != null) {
                        val cropped = MediaUtils.cropBitmapSafely(
                            validBitmap,
                            cropRect.left,
                            cropRect.top,
                            cropRect.right,
                            cropRect.bottom,
                        )
                        if (cropped !== validBitmap) validBitmap.recycle()
                        pinnedWindowViews.forEach { it.visibility = View.VISIBLE }
                        floatingCalcView?.visibility = View.VISIBLE
                        // Double-check cropped region is not an unrendered blank/black patch
                        if (MediaUtils.isUnrenderedOrBlack(cropped)) {
                            cropped.recycle()
                            restoreOverlaysAfterCapture(reopenSmartSelect = true)
                            showFloatingToast(copy.captureFailed)
                        } else {
                            executeSmartSelectAction(action, cropped)
                        }
                    } else {
                        restoreOverlaysAfterCapture(reopenSmartSelect = true)
                        showFloatingToast(copy.captureFailed)
                    }
                }
            }

            runCatching {
                startForegroundSafely(includeMediaProjection = true)
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val projection = mpm.getMediaProjection(resultCode, resultData)
                    ?: throw IllegalStateException("MediaProjection unavailable")
                activeMediaProjection = projection

                val (width, height) = realDisplaySize()
                val density = resources.displayMetrics.densityDpi

                val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 5)
                imageReader = reader

                val callback = object : MediaProjection.Callback() {
                    override fun onStop() {
                        if (!finished.get()) finishWithBitmap(null)
                    }
                }
                projection.registerCallback(callback, mainHandler)

                reader.setOnImageAvailableListener({ r ->
                    if (finished.get()) return@setOnImageAvailableListener
                    val image = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                    var rawFrame: Bitmap? = null
                    try {
                        val plane = image.planes[0]
                        val buffer = plane.buffer
                        buffer.rewind()
                        val pixelStride = plane.pixelStride.coerceAtLeast(4)
                        val rowStride = plane.rowStride
                        val rowBytes = width * pixelStride
                        val limit = buffer.limit()
                        val requiredTight = width * height * 4
                        val clean = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        if (pixelStride == 4 && rowStride == rowBytes && limit >= requiredTight) {
                            clean.copyPixelsFromBuffer(buffer)
                        } else {
                            val pixels = IntArray(width * height)
                            val rowBuffer = ByteArray(rowBytes)
                            val maxRows = minOf(height, limit / rowStride.coerceAtLeast(1))
                            for (y in 0 until maxRows) {
                                val rowStart = y * rowStride
                                val avail = (limit - rowStart).coerceAtLeast(0)
                                val toRead = minOf(rowBytes, avail)
                                if (toRead < 4) break
                                buffer.position(rowStart)
                                buffer.get(rowBuffer, 0, toRead)
                                var bi = 0
                                val rowOut = y * width
                                val maxCols = minOf(width, toRead / pixelStride)
                                for (x in 0 until maxCols) {
                                    val rr = rowBuffer[bi].toInt() and 0xFF
                                    val gg = rowBuffer[bi + 1].toInt() and 0xFF
                                    val bb = rowBuffer[bi + 2].toInt() and 0xFF
                                    val aa = rowBuffer[bi + 3].toInt() and 0xFF
                                    pixels[rowOut + x] = Color.argb(aa, rr, gg, bb)
                                    bi += pixelStride
                                }
                            }
                            clean.setPixels(pixels, 0, width, 0, 0, width, height)
                        }
                        rawFrame = clean
                    } catch (_: Throwable) {
                        rawFrame?.recycle()
                        rawFrame = null
                    } finally {
                        image.close()
                    }

                    val attempt = frameAttempts.incrementAndGet()
                    val frame = rawFrame
                    if (frame != null) {
                        // Validate RAW alpha + RGB BEFORE forcing opacity so transparent empty buffers
                        // never get converted into solid black saved photos.
                        if (!MediaUtils.isUnrenderedOrBlack(frame)) {
                            val opaque = MediaUtils.ensureOpaqueSoftwareBitmap(frame)
                            if (opaque !== frame) frame.recycle()
                            finishWithBitmap(opaque)
                        } else {
                            frame.recycle()
                            if (attempt >= 16) {
                                finishWithBitmap(null)
                            }
                        }
                    } else if (attempt >= 16) {
                        finishWithBitmap(null)
                    }
                }, captureHandler)

                virtualDisplay = projection.createVirtualDisplay(
                    "EdgeFlowSmartSelect",
                    width,
                    height,
                    density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    reader.surface,
                    null,
                    captureHandler,
                )

                // Safety timeout so UI never hangs if the device stops sending frames
                mainHandler.postDelayed({
                    if (!finished.get()) finishWithBitmap(null)
                }, 2600L)
            }.onFailure {
                cleanupCapture()
                restoreOverlaysAfterCapture(reopenSmartSelect = true)
                showFloatingToast(copy.captureFailed)
            }
        }, 350L)
    }

    private fun releaseProjection() {
        runCatching { activeMediaProjection?.stop() }
        activeMediaProjection = null
        runCatching { startForegroundSafely(includeMediaProjection = false) }
    }

    private fun executeSmartSelectAction(action: SmartSelectAction, cropped: Bitmap) {
        val copy = copyFor(currentSettings.languageCode)
        serviceScope.launch {
            val opaque = withContext(Dispatchers.Default) {
                MediaUtils.ensureOpaqueSoftwareBitmap(cropped)
            }
            if (opaque !== cropped) cropped.recycle()
            handleView?.visibility = View.VISIBLE
            when (action) {
                SmartSelectAction.SAVE -> {
                    val file = MediaUtils.saveBitmapInternal(this@EdgeOverlayService, opaque, prefix = "clip")
                    val savedOk = MediaUtils.saveBitmapToGallery(this@EdgeOverlayService, opaque)
                    db.savedClipDao().insert(
                        SavedClipEntity(
                            title = copy.smartSelect,
                            filePath = file.absolutePath,
                            mimeType = "image/png",
                            width = opaque.width,
                            height = opaque.height,
                        )
                    )
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    showFloatingToast(if (savedOk) copy.savedToGallery else copy.saveFailed)
                }
                SmartSelectAction.COPY -> {
                    val file = MediaUtils.saveBitmapInternal(this@EdgeOverlayService, opaque, prefix = "copy")
                    val copiedOk = MediaUtils.copyImageToClipboard(this@EdgeOverlayService, file)
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    showFloatingToast(if (copiedOk) copy.copiedToClipboard else copy.copyFailed)
                }
                SmartSelectAction.SHARE -> {
                    val file = MediaUtils.saveBitmapInternal(this@EdgeOverlayService, opaque, prefix = "share")
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    MediaUtils.shareFile(this@EdgeOverlayService, file, "image/png")
                }
                SmartSelectAction.PIN -> {
                    val file = MediaUtils.saveBitmapInternal(this@EdgeOverlayService, opaque, prefix = "pin")
                    db.savedClipDao().insert(
                        SavedClipEntity(
                            title = copy.smartSelect,
                            filePath = file.absolutePath,
                            mimeType = "image/png",
                            width = opaque.width,
                            height = opaque.height,
                            isPinnedOnHome = false,
                        )
                    )
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    spawnFloatingPinnedClip(opaque)
                    showFloatingToast(copy.pinnedToScreen)
                }
                SmartSelectAction.EDIT -> {
                    val file = MediaUtils.saveBitmapInternal(this@EdgeOverlayService, opaque, prefix = "edit")
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    val intent = Intent(this@EdgeOverlayService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(EXTRA_EDIT_IMAGE_PATH, file.absolutePath)
                    }
                    startActivity(intent)
                }
                SmartSelectAction.WALLPAPER_HOME -> {
                    val ok = MediaUtils.setDeviceWallpaper(this@EdgeOverlayService, opaque, WallpaperManager.FLAG_SYSTEM)
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    showFloatingToast(if (ok) copy.wallpaperSetSuccess else copy.saveFailed)
                }
                SmartSelectAction.WALLPAPER_LOCK -> {
                    val ok = MediaUtils.setDeviceWallpaper(this@EdgeOverlayService, opaque, WallpaperManager.FLAG_LOCK)
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    showFloatingToast(if (ok) copy.wallpaperSetSuccess else copy.saveFailed)
                }
                SmartSelectAction.WALLPAPER_BOTH -> {
                    val ok = MediaUtils.setDeviceWallpaper(
                        this@EdgeOverlayService,
                        opaque,
                        WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
                    )
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    showFloatingToast(if (ok) copy.wallpaperSetSuccess else copy.saveFailed)
                }
                SmartSelectAction.GIF_ZOOM,
                SmartSelectAction.GIF_PULSE,
                SmartSelectAction.GIF_SHIMMER,
                SmartSelectAction.GIF_SLIDE -> {
                    val effect = action.toGifEffectOrNull()!!
                    showFloatingToast("GIF...")
                    val bytes = withContext(Dispatchers.Default) {
                        OfflineGifEncoder.generateAnimatedGif(opaque, effect)
                    }
                    val file = MediaUtils.saveBytesInternal(this@EdgeOverlayService, bytes, "gif", prefix = "gif")
                    val gifOk = MediaUtils.saveGifToGallery(this@EdgeOverlayService, bytes)
                    db.savedClipDao().insert(
                        SavedClipEntity(
                            title = "GIF • ${effect.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            filePath = file.absolutePath,
                            mimeType = "image/gif",
                            width = opaque.width,
                            height = opaque.height,
                        )
                    )
                    pendingUiCropRect = null
                    pendingScreenCropRect = null
                    showFloatingToast(if (gifOk) "GIF • ${copy.savedToGallery}" else copy.saveFailed)
                }
            }
        }
    }

    /**
     * Pins a cropped Smart Select image as a real draggable floating window directly on the mobile screen!
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun spawnFloatingPinnedClip(bitmap: Bitmap) {
        if (!Settings.canDrawOverlays(this)) return
        val aspect = (bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)).coerceIn(0.6f, 1.8f)
        val winW = dp(164f)
        val winH = (winW * aspect).roundToInt().coerceIn(dp(110f), dp(260f))

        val card = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18f).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(2f), Color.rgb(0, 180, 255))
            }
            clipToOutline = true
            elevation = dp(14f).toFloat()
        }

        val img = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        card.addView(img, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val closeBtn = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(175, 0, 0, 0))
            }
            setOnClickListener {
                runCatching { windowManager.removeView(card) }
                pinnedWindowViews.remove(card)
            }
        }
        closeBtn.addView(
            TextView(this).apply {
                text = "×"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                gravity = Gravity.CENTER
            },
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        card.addView(
            closeBtn,
            FrameLayout.LayoutParams(dp(28f), dp(28f), Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(6f), dp(6f), 0)
            },
        )

        val params = WindowManager.LayoutParams(
            winW,
            winH,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24f)
            y = dp(140f)
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        card.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = params.x
                    startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (ev.rawX - downX).roundToInt()
                    params.y = startY + (ev.rawY - downY).roundToInt()
                    runCatching { windowManager.updateViewLayout(v, params) }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(card, params)
            pinnedWindowViews.add(card)
        }
    }

    private fun showFloatingToast(message: String) {
        if (!Settings.canDrawOverlays(this)) return
        activeToastView?.let { v -> runCatching { windowManager.removeView(v) } }
        activeToastView = null

        val pill = TextView(this).apply {
            text = message
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(18f), dp(10f), dp(18f), dp(10f))
            elevation = dp(12f).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f).toFloat()
                setColor(Color.argb(232, 14, 29, 51))
                setStroke(dp(1f).coerceAtLeast(1), Color.argb(120, 255, 255, 255))
            }
            alpha = 0f
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(90f)
        }

        runCatching {
            windowManager.addView(pill, params)
            activeToastView = pill
            pill.animate().alpha(1f).setDuration(180L).start()
            serviceScope.launch {
                delay(2300L)
                if (activeToastView === pill) {
                    pill.animate().alpha(0f).setDuration(220L).withEndAction {
                        runCatching { windowManager.removeView(pill) }
                        if (activeToastView === pill) activeToastView = null
                    }.start()
                }
            }
        }
    }

    private fun buildFloatingTorchButton(glass: PanelGlassStyle, onClick: () -> Unit): FrameLayout {
        val btn = FrameLayout(this).apply {
            contentDescription = copyFor(currentSettings.languageCode).flashlight
            elevation = dp(8f).toFloat()
            setOnClickListener {
                if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }
        val icon = ImageView(this).apply {
            setImageDrawable(TorchBoltDrawable(glass.textColor.toArgb()))
        }
        activeTorchIconView = icon
        btn.addView(icon, FrameLayout.LayoutParams(dp(22f), dp(22f), Gravity.CENTER))
        return btn
    }

    private fun toggleTorchFromOverlay() {
        val copy = copyFor(currentSettings.languageCode)
        val camId = torchCameraId ?: findTorchCameraId(this).also { torchCameraId = it }
        val cm = cameraManager ?: (getSystemService(Context.CAMERA_SERVICE) as? CameraManager).also { cameraManager = it }
        if (camId == null || cm == null) {
            showFloatingToast(copy.flashlightUnavailable)
            return
        }
        val next = !isTorchOn
        runCatching {
            cm.setTorchMode(camId, next)
            isTorchOn = next
            updateTorchButtonVisual()
            showFloatingToast(if (next) copy.flashlightOn else copy.flashlightOff)
        }.onFailure {
            showFloatingToast(copy.flashlightUnavailable)
        }
    }

    private fun updateTorchButtonVisual() {
        val btn = activeTorchBtn ?: return
        val glass = PanelGlassStyle.fromId(currentSettings.glassStyleId)
        val baseRgb = glass.surfaceColor.toArgb()
        val op = currentSettings.panelOpacity.coerceIn(0.25f, 0.98f)
        val strokeAlpha = (op * 0.65f + 0.25f).coerceIn(0.35f, 0.90f)
        btn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (isTorchOn) Color.rgb(255, 176, 32)
                else withAlpha(baseRgb, (op + 0.04f).coerceAtMost(0.96f))
            )
            setStroke(
                dp(1f).coerceAtLeast(1),
                if (isTorchOn) Color.argb(220, 255, 255, 255) else withAlpha(glass.borderColor.toArgb(), strokeAlpha),
            )
        }
        activeTorchIconView?.setImageDrawable(
            TorchBoltDrawable(if (isTorchOn) Color.rgb(32, 22, 0) else glass.textColor.toArgb())
        )
    }

    private fun dismissFloatingCalculator() {
        floatingCalcView?.let { v -> runCatching { windowManager.removeView(v) } }
        floatingCalcView = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingCalculator() {
        if (!Settings.canDrawOverlays(this)) return
        dismissFloatingCalculator()

        val copy = copyFor(currentSettings.languageCode)
        val glass = PanelGlassStyle.fromId(currentSettings.glassStyleId)
        val textColor = glass.textColor.toArgb()
        val subColor = withAlpha(textColor, 0.65f)
        val luminance = (0.299 * Color.red(textColor) + 0.587 * Color.green(textColor) + 0.114 * Color.blue(textColor)) / 255.0
        val isDarkText = luminance <= 0.5
        val accent = Color.rgb(255, 138, 0)

        var expr = ""

        val rootCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(18f).toFloat()
            setPadding(dp(12f), dp(10f), dp(12f), dp(12f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26f).toFloat()
                setColor(withAlpha(glass.surfaceColor.toArgb(), if (isDarkText) 0.94f else 0.92f))
                setStroke(dp(1.2f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), 0.90f))
            }
        }

        val winParams = WindowManager.LayoutParams(
            dp(256f),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(130f)
        }

        // Draggable Header Row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), 0, 0, dp(4f))
        }
        val titleTv = TextView(this).apply {
            text = copy.calculator
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        header.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val expandBtn = TextView(this).apply {
            text = "↗"
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            contentDescription = copy.unitConverter
            setOnClickListener {
                dismissFloatingCalculator()
                openAppTool("calculator")
            }
        }
        val closeBtn = TextView(this).apply {
            text = "×"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            contentDescription = copy.done
            setOnClickListener { dismissFloatingCalculator() }
        }
        header.addView(expandBtn, LinearLayout.LayoutParams(dp(34f), dp(34f)))
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(34f), dp(34f)))
        rootCard.addView(header)

        // Drag support on header
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        header.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    startX = winParams.x; startY = winParams.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    winParams.x = startX + (ev.rawX - downX).roundToInt()
                    winParams.y = startY + (ev.rawY - downY).roundToInt()
                    runCatching { windowManager.updateViewLayout(rootCard, winParams) }
                    true
                }
                else -> false
            }
        }

        // Display Box (tap result to copy!)
        val exprTv = TextView(this).apply {
            text = ""
            setTextColor(subColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            gravity = Gravity.END
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
            typeface = Typeface.MONOSPACE
        }
        val resultTv = TextView(this).apply {
            text = "0"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.END
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
        }
        val displayBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16f).toFloat()
                setColor(withAlpha(textColor, 0.08f))
            }
            setOnClickListener {
                val value = resultTv.text.toString()
                MediaUtils.copyTextToClipboard(this@EdgeOverlayService, value)
                showFloatingToast(copy.copiedResult)
            }
            addView(exprTv)
            addView(resultTv)
        }
        rootCard.addView(
            displayBox,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8f)
            },
        )

        fun refreshDisplay() {
            exprTv.text = expr
            resultTv.text = if (expr.isEmpty()) "0" else OfflineCalculator.evaluate(expr)?.let { OfflineCalculator.format(it) } ?: "…"
        }

        val rows = listOf(
            listOf("C", "%", "⌫", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "=", "Copy"),
        )
        val ops = setOf("+", "−", "×", "÷")
        rows.forEach { r ->
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            r.forEachIndexed { idx, key ->
                val isEq = key == "="
                val isOp = key in ops
                val isClear = key == "C"
                val keyBg = when {
                    isEq -> accent
                    isOp -> withAlpha(accent, 0.20f)
                    isClear -> Color.argb(38, 229, 57, 53)
                    else -> withAlpha(textColor, 0.08f)
                }
                val keyInk = when {
                    isEq -> Color.WHITE
                    isOp -> accent
                    isClear -> Color.rgb(229, 57, 53)
                    else -> textColor
                }
                val tv = TextView(this).apply {
                    text = if (key == "Copy") "⧉" else key
                    setTextColor(keyInk)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isOp || isEq) 18f else 15f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(13f).toFloat()
                        setColor(keyBg)
                    }
                    setOnClickListener {
                        if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        when (key) {
                            "C" -> expr = ""
                            "⌫" -> if (expr.isNotEmpty()) expr = expr.dropLast(1)
                            "=" -> OfflineCalculator.evaluate(expr)?.let { expr = OfflineCalculator.format(it) }
                            "Copy" -> {
                                MediaUtils.copyTextToClipboard(this@EdgeOverlayService, resultTv.text.toString())
                                showFloatingToast(copy.copiedResult)
                            }
                            else -> {
                                if (key in ops && expr.isEmpty()) return@setOnClickListener
                                if (key in ops && expr.last().toString() in ops) {
                                    expr = expr.dropLast(1) + key
                                } else {
                                    if (key == ".") {
                                        val last = expr.split('+', '−', '×', '÷').lastOrNull().orEmpty()
                                        if (last.contains('.')) return@setOnClickListener
                                        if (last.isEmpty()) expr += "0"
                                    }
                                    expr += key
                                }
                            }
                        }
                        refreshDisplay()
                    }
                }
                line.addView(
                    tv,
                    LinearLayout.LayoutParams(0, dp(42f), 1f).apply {
                        if (idx < r.lastIndex) rightMargin = dp(5f)
                    },
                )
            }
            rootCard.addView(
                line,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(5f)
                },
            )
        }

        runCatching {
            windowManager.addView(rootCard, winParams)
            floatingCalcView = rootCard
        }
    }

    private fun buildFloatingAdjustButton(glass: PanelGlassStyle, onClick: () -> Unit): FrameLayout {
        val btn = FrameLayout(this).apply {
            contentDescription = copyFor(currentSettings.languageCode).adjustPanel
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(glass.surfaceColor.toArgb(), (currentSettings.panelOpacity + 0.04f).coerceAtMost(0.96f)))
                setStroke(dp(1f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), 0.78f))
            }
            elevation = dp(8f).toFloat()
            setOnClickListener {
                if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }
        val icon = ImageView(this).apply {
            setImageDrawable(AdjustSlidersDrawable(glass.textColor.toArgb()))
        }
        activeAdjustIconView = icon
        btn.addView(icon, FrameLayout.LayoutParams(dp(22f), dp(22f), Gravity.CENTER))
        return btn
    }

    private fun buildFloatingSettingsButton(glass: PanelGlassStyle, onClick: () -> Unit): FrameLayout {
        val btn = FrameLayout(this).apply {
            contentDescription = copyFor(currentSettings.languageCode).settings
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(glass.surfaceColor.toArgb(), (currentSettings.panelOpacity + 0.04f).coerceAtMost(0.96f)))
                setStroke(dp(1f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), 0.78f))
            }
            elevation = dp(8f).toFloat()
            setOnClickListener {
                if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }
        btn.addView(ImageView(this).apply { setImageDrawable(GearVectorDrawable(glass.textColor.toArgb())) }, FrameLayout.LayoutParams(dp(22f), dp(22f), Gravity.CENTER))
        return btn
    }

    private fun toggleAdjustCard(
        root: FrameLayout,
        glass: PanelGlassStyle,
        copy: com.example.util.AppCopy,
        forceClose: Boolean = false,
    ) {
        val existing = activeAdjustCard
        if (forceClose || existing != null) {
            isAdjustCardOpen = false
            activeAdjustCard = null
            updateAdjustButtonTint(glass, active = false)
            if (existing != null) {
                existing.animate()
                    .alpha(0f)
                    .scaleX(0.92f)
                    .scaleY(0.92f)
                    .setDuration(140L)
                    .withEndAction { root.removeView(existing) }
                    .start()
            }
            return
        }

        isAdjustCardOpen = true
        updateAdjustButtonTint(glass, active = true)
        val onRight = currentSettings.panelOnRight
        val card = buildLiveAdjustCard(glass, copy) {
            toggleAdjustCard(root, glass, copy, forceClose = true)
        }
        activeAdjustCard = card

        val lp = FrameLayout.LayoutParams(
            dp(224f),
            FrameLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            // Keep the live adjustment card on the open opposite side so the full Edge Panel stays visible
            gravity = (if (onRight) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
            if (onRight) leftMargin = dp(12f) else rightMargin = dp(12f)
            bottomMargin = dp(16f)
        }
        card.alpha = 0f
        card.scaleX = 0.92f
        card.scaleY = 0.92f
        root.addView(card, lp)
        card.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(190L)
            .setInterpolator(OvershootInterpolator(0.8f))
            .start()
    }

    private fun updateAdjustButtonTint(glass: PanelGlassStyle, active: Boolean) {
        val btn = activeAdjustBtn ?: return
        val accent = Color.rgb(18, 152, 245)
        btn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (active) {
                    withAlpha(accent, 0.92f)
                } else {
                    withAlpha(glass.surfaceColor.toArgb(), (currentSettings.panelOpacity + 0.04f).coerceAtMost(0.96f))
                },
            )
            setStroke(
                dp(1f).coerceAtLeast(1),
                if (active) Color.argb(210, 255, 255, 255) else withAlpha(glass.borderColor.toArgb(), 0.78f),
            )
        }
        activeAdjustIconView?.setImageDrawable(
            AdjustSlidersDrawable(if (active) Color.WHITE else glass.textColor.toArgb()),
        )
    }

    private fun buildLiveAdjustCard(
        glass: PanelGlassStyle,
        copy: com.example.util.AppCopy,
        onClose: () -> Unit,
    ): View {
        val accent = Color.rgb(18, 152, 245)
        val textColor = glass.textColor.toArgb()
        val subTextColor = withAlpha(textColor, 0.72f)
        val luminance = (0.299 * Color.red(textColor) + 0.587 * Color.green(textColor) + 0.114 * Color.blue(textColor)) / 255.0
        val isLightText = luminance > 0.5

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            elevation = dp(18f).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24f).toFloat()
                setColor(
                    withAlpha(
                        glass.surfaceColor.toArgb(),
                        if (isLightText) 0.92f else 0.94f,
                    ),
                )
                setStroke(dp(1.2f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), 0.88f))
            }
        }

        // Header row: title + close button
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(this).apply {
                text = copy.adjustPanel
                setTextColor(textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        val closeBtn = FrameLayout(this).apply {
            contentDescription = copy.done
            setOnClickListener {
                if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClose()
            }
        }
        val closeCircle = TextView(this).apply {
            text = "×"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(textColor, 0.12f))
            }
        }
        closeBtn.addView(closeCircle, FrameLayout.LayoutParams(dp(30f), dp(30f), Gravity.CENTER))
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(40f), dp(40f)))
        card.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val sliderUpdaters = mutableListOf<() -> Unit>()

        fun addLiveSlider(
            label: String,
            minVal: Float,
            maxVal: Float,
            getter: (EdgePanelSettings) -> Float,
            format: (Float) -> String,
            setter: (EdgePanelSettings, Float) -> EdgePanelSettings,
        ) {
            val steps = 100
            val labelRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6f), 0, 0)
            }
            val titleTv = TextView(this).apply {
                text = label
                setTextColor(subTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            val valueTv = TextView(this).apply {
                text = format(getter(currentSettings))
                setTextColor(accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            labelRow.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            labelRow.addView(valueTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            card.addView(labelRow)

            val bar = SeekBar(this).apply {
                max = steps
                val cur = getter(currentSettings).coerceIn(minVal, maxVal)
                progress = (((cur - minVal) / (maxVal - minVal)) * steps).roundToInt().coerceIn(0, steps)
                progressTintList = ColorStateList.valueOf(accent)
                thumbTintList = ColorStateList.valueOf(accent)
                progressBackgroundTintList = ColorStateList.valueOf(withAlpha(textColor, 0.22f))
                setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        val nextVal = minVal + (progress.toFloat() / steps) * (maxVal - minVal)
                        valueTv.text = format(nextVal)
                        val updated = setter(currentSettings, nextVal)
                        currentSettings = updated
                        applyLivePanelAppearance(updated)
                        updateHandlePillAppearance(updated)
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                        isDraggingAdjustSlider = true
                    }

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                        isDraggingAdjustSlider = false
                        val snapshot = currentSettings
                        settingsRepo.update { snapshot }
                    }
                })
            }
            card.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(32f)))
            sliderUpdaters += {
                val cur = getter(currentSettings).coerceIn(minVal, maxVal)
                bar.progress = (((cur - minVal) / (maxVal - minVal)) * steps).roundToInt().coerceIn(0, steps)
                valueTv.text = format(cur)
            }
        }

        addLiveSlider(
            label = copy.panelOpacity,
            minVal = 0.25f,
            maxVal = 0.98f,
            getter = { it.panelOpacity },
            format = { "${(it * 100).roundToInt()}%" },
            setter = { s, v -> s.copy(panelOpacity = v.coerceIn(0.25f, 0.98f)) },
        )
        addLiveSlider(
            label = copy.panelWidth,
            minVal = 78f,
            maxVal = 150f,
            getter = { it.panelWidthDp },
            format = { "${it.roundToInt()}dp" },
            setter = { s, v -> s.copy(panelWidthDp = v.coerceIn(78f, 150f)) },
        )
        addLiveSlider(
            label = copy.panelLength,
            minVal = 0.34f,
            maxVal = 0.88f,
            getter = { it.panelHeightFraction },
            format = { "${(it * 100).roundToInt()}%" },
            setter = { s, v -> s.copy(panelHeightFraction = v.coerceIn(0.34f, 0.88f)) },
        )
        addLiveSlider(
            label = copy.panelIconSize,
            minVal = 0.78f,
            maxVal = 1.25f,
            getter = { it.panelIconScale },
            format = { "${(it * 100).roundToInt()}%" },
            setter = { s, v -> s.copy(panelIconScale = v.coerceIn(0.78f, 1.25f)) },
        )
        addLiveSlider(
            label = copy.handleOpacity,
            minVal = 0.20f,
            maxVal = 1.0f,
            getter = { it.handleOpacity },
            format = { "${(it * 100).roundToInt()}%" },
            setter = { s, v -> s.copy(handleOpacity = v.coerceIn(0.20f, 1.0f)) },
        )

        val resetBtn = TextView(this).apply {
            text = copy.resetDefaults
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f).toFloat()
                setColor(withAlpha(accent, 0.14f))
                setStroke(dp(1f).coerceAtLeast(1), withAlpha(accent, 0.45f))
            }
            setOnClickListener {
                if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val reset = currentSettings.copy(
                    panelOpacity = 0.88f,
                    panelWidthDp = 104f,
                    panelHeightFraction = 0.68f,
                    panelIconScale = 1.0f,
                    handleOpacity = 0.72f,
                )
                currentSettings = reset
                sliderUpdaters.forEach { it() }
                applyLivePanelAppearance(reset)
                updateHandlePillAppearance(reset)
                settingsRepo.update { reset }
            }
        }
        card.addView(
            resetBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38f)).apply {
                topMargin = dp(8f)
            },
        )
        return card
    }

    private fun applyLivePanelAppearance(s: EdgePanelSettings) {
        val glass = PanelGlassStyle.fromId(s.glassStyleId)
        val baseRgb = glass.surfaceColor.toArgb()
        val op = s.panelOpacity.coerceIn(0.25f, 0.98f)
        val topAlpha = (op + 0.05f).coerceAtMost(0.98f)
        val midAlpha = (op - 0.08f).coerceAtLeast(0.18f)
        val bottomAlpha = op.coerceIn(0.22f, 0.98f)
        val strokeAlpha = (op * 0.65f + 0.25f).coerceIn(0.35f, 0.90f)

        activePanelBg?.apply {
            colors = intArrayOf(
                withAlpha(baseRgb, topAlpha),
                withAlpha(baseRgb, midAlpha),
                withAlpha(baseRgb, bottomAlpha),
            )
            setStroke(dp(1.2f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), strokeAlpha))
        }
        activePanelCard?.invalidate()

        val widthDp = s.panelWidthDp.coerceIn(78f, 150f)
        activePanelCardLp?.let { lp ->
            lp.width = dp(widthDp)
            activePanelCard?.layoutParams = lp
        }

        val targetScrollH = ((resources.displayMetrics.heightPixels * s.panelHeightFraction.coerceIn(0.34f, 0.88f)).roundToInt() - dp(58f))
            .coerceAtLeast(dp(120f))
        activePanelScroll?.let { scroll ->
            scroll.layoutParams = scroll.layoutParams.apply { height = targetScrollH }
        }

        val scale = s.panelIconScale.coerceIn(0.78f, 1.25f)
        val iconPx = dp(48f * scale)
        activePanelIconViews.forEach { iv ->
            iv.layoutParams = iv.layoutParams.apply {
                width = iconPx
                height = iconPx
            }
        }
        val labelSp = 10.5f * scale.coerceIn(0.84f, 1.18f)
        val labelW = dp((widthDp - 16f).coerceAtLeast(56f))
        activePanelLabelViews.forEach { tv ->
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp)
            tv.layoutParams = tv.layoutParams.apply { width = labelW }
        }
        activeDividerView?.let { div ->
            div.layoutParams = div.layoutParams.apply { width = dp((widthDp - 34f).coerceAtLeast(42f)) }
        }

        activeSettingsBtn?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(withAlpha(baseRgb, (op + 0.04f).coerceAtMost(0.96f)))
            setStroke(dp(1f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), strokeAlpha))
        }
        updateTorchButtonVisual()
        updateAdjustButtonTint(glass, active = isAdjustCardOpen)
    }

    private fun updateHandlePillAppearance(s: EdgePanelSettings) {
        val pill = activeHandlePill ?: return
        val glass = PanelGlassStyle.fromId(s.glassStyleId)
        val fill = withAlpha(glass.handleColor.toArgb(), s.handleOpacity.coerceIn(0.20f, 1.0f))
        val stroke = withAlpha(glass.borderColor.toArgb(), 0.80f)
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(99f).toFloat()
            setColor(fill)
            setStroke(dp(1f).coerceAtLeast(1), stroke)
        }
    }

    private fun buildFrostedPanelCard(
        glass: PanelGlassStyle,
        copy: com.example.util.AppCopy,
    ): View {
        activePanelIconViews.clear()
        activePanelLabelViews.clear()
        activeDividerView = null

        val baseRgb = glass.surfaceColor.toArgb()
        val op = currentSettings.panelOpacity.coerceIn(0.25f, 0.98f)
        val topAlpha = (op + 0.05f).coerceAtMost(0.98f)
        val midAlpha = (op - 0.08f).coerceAtLeast(0.18f)
        val bottomAlpha = op.coerceIn(0.22f, 0.98f)
        val strokeAlpha = (op * 0.65f + 0.25f).coerceIn(0.35f, 0.90f)

        val bg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                withAlpha(baseRgb, topAlpha),
                withAlpha(baseRgb, midAlpha),
                withAlpha(baseRgb, bottomAlpha),
            ),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28f).toFloat()
            setStroke(dp(1.2f).coerceAtLeast(1), withAlpha(glass.borderColor.toArgb(), strokeAlpha))
        }
        activePanelBg = bg

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4f), dp(10f), dp(4f), dp(8f))
            elevation = dp(14f).toFloat()
            background = bg
        }
        activePanelCard = wrapper

        val widthDp = currentSettings.panelWidthDp.coerceIn(78f, 150f)
        val targetScrollH = ((resources.displayMetrics.heightPixels * currentSettings.panelHeightFraction.coerceIn(0.34f, 0.88f)).roundToInt() - dp(58f))
            .coerceAtLeast(dp(120f))
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        activePanelScroll = scroll
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val tools = currentShortcuts.filter { it.category == "TOOL" && it.isEnabled }.sortedBy { it.sortOrder }
        val items = currentShortcuts.filter { it.category != "TOOL" && it.isEnabled }.sortedBy { it.sortOrder }

        tools.forEach { item -> list.addView(buildShortcutTile(item, glass, copy)) }
        if (tools.isNotEmpty() && items.isNotEmpty()) {
            val divider = DottedDividerView(this, withAlpha(glass.dividerColor.toArgb(), 0.6f))
            activeDividerView = divider
            list.addView(
                divider,
                LinearLayout.LayoutParams(dp((widthDp - 34f).coerceAtLeast(42f)), dp(8f)).apply {
                    topMargin = dp(4f)
                    bottomMargin = dp(4f)
                },
            )
        }
        items.forEach { item -> list.addView(buildShortcutTile(item, glass, copy)) }

        scroll.addView(list)
        wrapper.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, targetScrollH),
        )

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(2f), dp(4f), dp(2f), 0)
        }
        val appsBtn = FrameLayout(this).apply { setOnClickListener { openAppTool("all_apps") } }
        appsBtn.addView(ImageView(this).apply { setImageDrawable(AppsGridDrawable(glass.textColor.toArgb())) }, FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER))
        val editBtn = FrameLayout(this).apply { setOnClickListener { openAppTool("edit_panel") } }
        editBtn.addView(ImageView(this).apply { setImageDrawable(PencilDrawable(glass.textColor.toArgb())) }, FrameLayout.LayoutParams(dp(19f), dp(19f), Gravity.CENTER))
        footer.addView(appsBtn, LinearLayout.LayoutParams(dp(44f), dp(44f)))
        footer.addView(editBtn, LinearLayout.LayoutParams(dp(44f), dp(44f)))
        wrapper.addView(footer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        return wrapper
    }

    private fun buildShortcutTile(
        item: PanelShortcutEntity,
        glass: PanelGlassStyle,
        copy: com.example.util.AppCopy,
    ): View {
        val labelText = when (item.itemKey) {
            EdgeFlowRepository.KEY_SMART_SELECT -> copy.smartSelect
            EdgeFlowRepository.KEY_NOW_BRIEF -> copy.nowBrief
            EdgeFlowRepository.KEY_CREATIVE_STUDIO -> copy.creativeStudio
            EdgeFlowRepository.KEY_INTERPRETER -> copy.interpreter
            EdgeFlowRepository.KEY_NOTES -> copy.notes
            EdgeFlowRepository.KEY_GALLERY -> copy.gallery
            EdgeFlowRepository.KEY_CLOCK -> copy.clock
            EdgeFlowRepository.KEY_CALENDAR -> copy.calendar
            EdgeFlowRepository.KEY_CALCULATOR -> copy.calculator
            else -> item.label
        }

        val scale = currentSettings.panelIconScale.coerceIn(0.78f, 1.25f)
        val iconPx = dp(48f * scale)
        val labelSp = 10.5f * scale.coerceIn(0.84f, 1.18f)
        val labelW = dp((currentSettings.panelWidthDp.coerceIn(78f, 150f) - 16f).coerceAtLeast(56f))

        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4f), dp(5f), dp(4f), dp(5f))
            setOnClickListener {
                if (currentSettings.hapticEnabled) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onShortcutTapped(item)
            }
        }
        val iconView = ImageView(this).apply {
            val drawable = if (item.category == "APP" && item.packageName != null) {
                runCatching { packageManager.getApplicationIcon(item.packageName) }.getOrNull()
                    ?: SquircleToolDrawable(item.itemKey)
            } else {
                SquircleToolDrawable(item.itemKey)
            }
            setImageDrawable(drawable)
            elevation = dp(3f).toFloat()
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        activePanelIconViews.add(iconView)
        tile.addView(iconView, LinearLayout.LayoutParams(iconPx, iconPx))

        val text = TextView(this).apply {
            this.text = labelText
            setTextColor(glass.textColor.toArgb())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, dp(3f), 0, 0)
        }
        activePanelLabelViews.add(text)
        tile.addView(text, LinearLayout.LayoutParams(labelW, LinearLayout.LayoutParams.WRAP_CONTENT))
        return tile
    }

    private fun onShortcutTapped(item: PanelShortcutEntity) {
        // SMART SELECT stays 100% on the mobile screen — NEVER opens MainActivity!
        if (item.itemKey == EdgeFlowRepository.KEY_SMART_SELECT) {
            showSmartSelectOverlayOnScreen()
            return
        }

        // CALCULATOR opens as a floating draggable mini-window directly over any screen!
        if (item.itemKey == EdgeFlowRepository.KEY_CALCULATOR) {
            dismissPanel(immediate = true)
            showFloatingCalculator()
            return
        }

        val toolKey = when (item.itemKey) {
            EdgeFlowRepository.KEY_NOW_BRIEF -> "now_brief"
            EdgeFlowRepository.KEY_CREATIVE_STUDIO -> "creative_studio"
            EdgeFlowRepository.KEY_INTERPRETER -> "interpreter"
            EdgeFlowRepository.KEY_NOTES -> "notes"
            EdgeFlowRepository.KEY_GALLERY -> "gallery"
            EdgeFlowRepository.KEY_CLOCK -> "clock"
            EdgeFlowRepository.KEY_CALENDAR -> "calendar"
            else -> null
        }

        if (currentSettings.autoCloseOnLaunch) dismissPanel()

        if (toolKey != null) {
            openAppTool(toolKey)
        } else {
            item.packageName?.let { pkg ->
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { startActivity(launch) }
                }
            }
        }
    }

    private fun openAppTool(toolKey: String) {
        if (currentSettings.autoCloseOnLaunch) dismissPanel()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_OPEN_TOOL, toolKey)
        }
        startActivity(intent)
    }

    private fun withAlpha(color: Int, alphaFraction: Float): Int =
        Color.argb((alphaFraction.coerceIn(0f, 1f) * 255).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
}

private class DottedDividerView(context: Context, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(6f, 8f), 0f)
    }
    override fun onDraw(canvas: Canvas) {
        canvas.drawLine(0f, height / 2f, width.toFloat(), height / 2f, paint)
    }
}

private class SquircleToolDrawable(private val itemKey: String) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val r = w * 0.30f
        rect.set(0f, 0f, w, h)
        val clipPath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        when (itemKey) {
            EdgeFlowRepository.KEY_SMART_SELECT -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, w, h, Color.rgb(26, 166, 255), Color.rgb(10, 124, 224), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.color = Color.WHITE
                paint.strokeWidth = w * 0.11f
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                val pad = w * 0.24f; val arm = w * 0.19f; val cr = w * 0.10f
                drawCorner(canvas, pad, pad, 1f, 1f, arm, cr)
                drawCorner(canvas, w - pad, pad, -1f, 1f, arm, cr)
                drawCorner(canvas, pad, h - pad, 1f, -1f, arm, cr)
                drawCorner(canvas, w - pad, h - pad, -1f, -1f, arm, cr)
            }
            EdgeFlowRepository.KEY_NOW_BRIEF -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, 0f, h, Color.rgb(157, 227, 125), Color.rgb(40, 191, 162), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.color = Color.argb(240, 255, 255, 255)
                canvas.drawCircle(w * 0.5f, h * 0.56f, w * 0.24f, paint)
                paint.color = Color.rgb(45, 175, 160)
                canvas.drawRect(0f, h * 0.55f, w, h, paint)
                paint.color = Color.argb(220, 255, 255, 255)
                paint.strokeWidth = w * 0.055f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(w * 0.2f, h * 0.55f, w * 0.8f, h * 0.55f, paint)
            }
            EdgeFlowRepository.KEY_CREATIVE_STUDIO -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, w, h, Color.WHITE, Color.rgb(236, 233, 255), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.color = Color.rgb(93, 82, 232)
                paint.strokeWidth = w * 0.09f
                paint.strokeCap = Paint.Cap.ROUND
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.62f)
                    quadTo(w * 0.42f, h * 0.24f, w * 0.52f, h * 0.48f)
                    quadTo(w * 0.60f, h * 0.66f, w * 0.74f, h * 0.28f)
                }
                canvas.drawPath(p, paint)
            }
            EdgeFlowRepository.KEY_INTERPRETER -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, w, h, Color.rgb(18, 152, 245), Color.rgb(40, 208, 216), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.color = Color.WHITE
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = w * 0.42f
                paint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText("A", w * 0.36f, h * 0.70f, paint)
                paint.textSize = w * 0.32f
                canvas.drawText("અ", w * 0.68f, h * 0.44f, paint)
            }
            EdgeFlowRepository.KEY_NOTES -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, 0f, h, Color.rgb(255, 95, 95), Color.rgb(240, 74, 79), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.color = Color.WHITE
                canvas.drawRoundRect(w * 0.24f, h * 0.20f, w * 0.78f, h * 0.80f, w * 0.08f, w * 0.08f, paint)
            }
            EdgeFlowRepository.KEY_GALLERY -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, w, h, Color.rgb(240, 85, 155), Color.rgb(255, 143, 66), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.color = Color.argb(240, 255, 255, 255)
                val cx = w / 2f; val cy = h / 2f
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    canvas.drawCircle(cx + (cos(a) * w * 0.18f).toFloat(), cy + (sin(a) * w * 0.18f).toFloat(), w * 0.10f, paint)
                }
            }
            EdgeFlowRepository.KEY_CLOCK -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(234, 239, 247)
                canvas.drawRect(rect, paint)
                paint.color = Color.WHITE
                canvas.drawCircle(w / 2f, h / 2f, w * 0.42f, paint)
                val cal = Calendar.getInstance()
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = Color.rgb(26, 37, 56)
                paint.strokeWidth = w * 0.06f
                val ha = ((cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f) * 30f - 90f) * PI / 180.0
                canvas.drawLine(w / 2f, h / 2f, w / 2f + (cos(ha) * w * 0.21f).toFloat(), h / 2f + (sin(ha) * w * 0.21f).toFloat(), paint)
                paint.strokeWidth = w * 0.045f
                val ma = (cal.get(Calendar.MINUTE) * 6f - 90f) * PI / 180.0
                canvas.drawLine(w / 2f, h / 2f, w / 2f + (cos(ma) * w * 0.30f).toFloat(), h / 2f + (sin(ma) * w * 0.30f).toFloat(), paint)
            }
            EdgeFlowRepository.KEY_CALENDAR -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                canvas.drawRect(rect, paint)
                paint.color = Color.rgb(0, 181, 200)
                canvas.drawRect(0f, 0f, w, h * 0.30f, paint)
                val cal = Calendar.getInstance()
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.color = Color.WHITE
                paint.textSize = w * 0.17f
                val day = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.ENGLISH)?.uppercase(Locale.ENGLISH) ?: "MON"
                canvas.drawText(day, w / 2f, h * 0.23f, paint)
                paint.color = Color.rgb(21, 34, 52)
                paint.textSize = w * 0.42f
                canvas.drawText(cal.get(Calendar.DAY_OF_MONTH).toString(), w / 2f, h * 0.78f, paint)
            }
            EdgeFlowRepository.KEY_CALCULATOR -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, w, h, Color.rgb(255, 176, 32), Color.rgb(255, 122, 0), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.color = Color.WHITE
                paint.strokeWidth = w * 0.085f
                paint.strokeCap = Paint.Cap.ROUND
                val pad = w * 0.22f
                val arm = w * 0.14f
                val lx = pad + arm * 0.5f
                val rx = w - pad - arm * 0.5f
                val ty = pad + arm * 0.5f
                val by = h - pad - arm * 0.5f
                canvas.drawLine(lx - arm / 2, ty, lx + arm / 2, ty, paint)
                canvas.drawLine(lx, ty - arm / 2, lx, ty + arm / 2, paint)
                canvas.drawLine(rx - arm / 2, ty, rx + arm / 2, ty, paint)
                val d = arm * 0.36f
                canvas.drawLine(lx - d, by - d, lx + d, by + d, paint)
                canvas.drawLine(lx + d, by - d, lx - d, by + d, paint)
                canvas.drawLine(rx - arm / 2, by - arm * 0.24f, rx + arm / 2, by - arm * 0.24f, paint)
                canvas.drawLine(rx - arm / 2, by + arm * 0.24f, rx + arm / 2, by + arm * 0.24f, paint)
            }
            else -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(0f, 0f, w, h, Color.rgb(79, 141, 255), Color.rgb(40, 195, 200), Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint)
                paint.shader = null
            }
        }
        canvas.restore()
    }
    private fun drawCorner(canvas: Canvas, x: Float, y: Float, dx: Float, dy: Float, arm: Float, cr: Float) {
        val p = Path().apply {
            moveTo(x, y + dy * arm)
            lineTo(x, y + dy * cr)
            quadTo(x, y, x + dx * cr, y)
            lineTo(x + dx * arm, y)
        }
        canvas.drawPath(p, paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private class AppsGridDrawable(color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    override fun draw(canvas: Canvas) {
        val step = bounds.width() / 3f; val r = step * 0.22f
        for (row in 0..2) for (col in 0..2) canvas.drawCircle(step * (col + 0.5f), step * (row + 0.5f), r, paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private class PencilDrawable(color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
        val p = Path().apply {
            moveTo(w * 0.2f, h * 0.8f); lineTo(w * 0.26f, h * 0.58f)
            lineTo(w * 0.68f, h * 0.16f); lineTo(w * 0.84f, h * 0.32f); lineTo(w * 0.42f, h * 0.74f); close()
        }
        canvas.drawPath(p, paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private class GearVectorDrawable(color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
    }
    override fun draw(canvas: Canvas) {
        val cx = bounds.width() / 2f; val cy = bounds.height() / 2f; val r = bounds.width() * 0.28f
        canvas.drawCircle(cx, cy, r * 0.65f, paint)
        for (i in 0 until 8) {
            val a = i * (PI / 4.0)
            canvas.drawLine(
                cx + (cos(a) * r * 0.9f).toFloat(), cy + (sin(a) * r * 0.9f).toFloat(),
                cx + (cos(a) * r * 1.38f).toFloat(), cy + (sin(a) * r * 1.38f).toFloat(), paint,
            )
        }
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private class AdjustSlidersDrawable(private val color: Int) : Drawable() {
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val pad = w * 0.14f
        val r = w * 0.11f
        val ys = floatArrayOf(h * 0.24f, h * 0.50f, h * 0.76f)
        val ks = floatArrayOf(w * 0.62f, w * 0.36f, w * 0.70f)
        for (i in 0..2) {
            canvas.drawLine(pad, ys[i], w - pad, ys[i], linePaint)
            canvas.drawCircle(ks[i], ys[i], r, knobPaint)
        }
    }
    override fun setAlpha(alpha: Int) { linePaint.alpha = alpha; knobPaint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { linePaint.colorFilter = colorFilter; knobPaint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private class TorchBoltDrawable(private val color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val path = Path().apply {
            moveTo(w * 0.56f, h * 0.08f)
            lineTo(w * 0.22f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.92f)
            lineTo(w * 0.78f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        canvas.drawPath(path, paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
