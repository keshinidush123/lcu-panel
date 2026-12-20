package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.EdgeFlowRepository
import com.example.data.SavedClipEntity
import com.example.service.EdgeOverlayService
import com.example.service.EdgeScreenshotAccessibilityService
import com.example.ui.ActiveOverlay
import com.example.ui.EdgeFlowViewModel
import com.example.ui.components.EdgePanelOverlay
import com.example.ui.components.EdgeShortcutSquircle
import com.example.ui.components.WorkspaceBackdrop
import com.example.ui.screens.AllAppsDrawerScreen
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ClockScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.EditPanelScreen
import com.example.ui.screens.GalleryVaultScreen
import com.example.ui.screens.InterpreterScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.NowBriefSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartSelectOverlay
import com.example.ui.theme.EdgeFlowTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.MediaUtils
import com.example.util.copyFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkTool = MutableStateFlow<String?>(null)
    private val pendingEditImagePath = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkTool.value = intent?.getStringExtra(EdgeOverlayService.EXTRA_OPEN_TOOL)
        pendingEditImagePath.value = intent?.getStringExtra(EdgeOverlayService.EXTRA_EDIT_IMAGE_PATH)
        setContent {
            val vm: EdgeFlowViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val deepLink by pendingDeepLinkTool.collectAsStateWithLifecycle()
            val editPath by pendingEditImagePath.collectAsStateWithLifecycle()

            LaunchedEffect(deepLink) {
                val tool = deepLink ?: return@LaunchedEffect
                when (tool) {
                    "smart_select" -> vm.openOverlay(ActiveOverlay.SmartSelect)
                    "now_brief" -> vm.openOverlay(ActiveOverlay.NowBrief)
                    "creative_studio" -> vm.openStudioWithBackground(null)
                    "interpreter" -> vm.openOverlay(ActiveOverlay.Interpreter)
                    "notes" -> vm.openOverlay(ActiveOverlay.Notes)
                    "gallery" -> vm.openOverlay(ActiveOverlay.Gallery)
                    "clock" -> vm.openOverlay(ActiveOverlay.Clock)
                    "calendar" -> vm.openOverlay(ActiveOverlay.Calendar)
                    "calculator" -> vm.openOverlay(ActiveOverlay.Calculator)
                    "all_apps" -> vm.openOverlay(ActiveOverlay.AllApps)
                    "edit_panel" -> vm.openOverlay(ActiveOverlay.EditPanel)
                    "settings" -> vm.openOverlay(ActiveOverlay.Settings)
                }
                pendingDeepLinkTool.value = null
            }

            LaunchedEffect(editPath) {
                val path = editPath ?: return@LaunchedEffect
                val bmp = MediaUtils.loadBitmapFromFile(path, maxSize = 1440)
                if (bmp != null) {
                    vm.openStudioWithBackground(bmp)
                }
                pendingEditImagePath.value = null
            }

            EdgeFlowTheme(darkTheme = settings.useDarkUi, dynamicColor = false) {
                EdgeFlowAppRoot(vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkTool.value = intent.getStringExtra(EdgeOverlayService.EXTRA_OPEN_TOOL)
        pendingEditImagePath.value = intent.getStringExtra(EdgeOverlayService.EXTRA_EDIT_IMAGE_PATH)
    }
}

@Composable
private fun EdgeFlowAppRoot(vm: EdgeFlowViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val copy = remember(settings.languageCode) { copyFor(settings.languageCode) }
    val isPanelOpen by vm.isPanelOpen.collectAsStateWithLifecycle()
    val activeOverlay by vm.activeOverlay.collectAsStateWithLifecycle()
    val shortcuts by vm.panelShortcuts.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val savedClips by vm.savedClips.collectAsStateWithLifecycle()
    val pinnedClips by vm.pinnedClips.collectAsStateWithLifecycle()
    val events by vm.calendarEvents.collectAsStateWithLifecycle()
    val phrases by vm.phrases.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val battery by vm.batteryPercent.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val customBackdrop by vm.customBackdropBitmap.collectAsStateWithLifecycle()
    val smartSelectSrc by vm.smartSelectSource.collectAsStateWithLifecycle()
    val studioBg by vm.studioBackground.collectAsStateWithLifecycle()
    val gifPreviewBytes by vm.gifPreviewBytes.collectAsStateWithLifecycle()
    val isOverlayRunning by EdgeOverlayService.isRunning.collectAsStateWithLifecycle()
    val isAccessibilityConnected by EdgeScreenshotAccessibilityService.isConnected.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val workspaceGraphicsLayer = rememberGraphicsLayer()

    var showOverlayPermDialog by remember { mutableStateOf(false) }
    var showInstantCaptureDialog by remember { mutableStateOf(false) }
    var pendingApplyOnResume by remember { mutableStateOf(false) }
    var instantCaptureEnabled by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                EdgeScreenshotAccessibilityService.isEnabledInSettings(context)
        )
    }

    LaunchedEffect(isAccessibilityConnected) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            instantCaptureEnabled = isAccessibilityConnected ||
                EdgeScreenshotAccessibilityService.isEnabledInSettings(context)
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Non-blocking: start overlay regardless so user never gets stuck
        EdgeOverlayService.startOrRefresh(context)
        vm.emitToast(copy.overlayAppliedToast)
    }

    fun applyEdgePanelToHome() {
        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermDialog = true
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            EdgeOverlayService.startOrRefresh(context)
            vm.emitToast(copy.overlayAppliedToast)
        }
    }

    fun stopHomeEdgePanel() {
        EdgeOverlayService.stop(context)
        vm.emitToast(copy.overlayStoppedToast)
    }

    fun openInstantCaptureSetup() {
        showInstantCaptureDialog = true
    }

    // Automatically apply overlay & refresh Instant Capture state on return from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    instantCaptureEnabled = EdgeScreenshotAccessibilityService.isEnabledInSettings(context)
                }
                if (pendingApplyOnResume) {
                    pendingApplyOnResume = false
                    if (Settings.canDrawOverlays(context)) {
                        applyEdgePanelToHome()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Close Edge Panel with back button when open on home
    BackHandler(enabled = isPanelOpen && activeOverlay == ActiveOverlay.None) {
        vm.closePanel()
    }

    LaunchedEffect(Unit) {
        vm.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission Android Photo Picker launchers
    val pickPhotoForSmartSelect = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { vm.openSmartSelectFromUri(it) }
    }

    val pickPhotoForBackdrop = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { vm.setCustomBackdropFromUri(it) }
    }

    val haptics = LocalHapticFeedback.current

    fun captureWorkspaceAndOpenSmartSelect() {
        scope.launch {
            vm.closePanel()
            delay(280L) // let Edge Panel slide-out settle completely
            var validCapture: Bitmap? = null
            repeat(3) { attempt ->
                withFrameNanos { }
                withFrameNanos { }
                val raw = runCatching {
                    workspaceGraphicsLayer.toImageBitmap().asAndroidBitmap()
                }.getOrNull()
                if (raw != null && !MediaUtils.isUnrenderedOrBlack(raw)) {
                    validCapture = MediaUtils.ensureOpaqueSoftwareBitmap(raw)
                    return@repeat
                }
                if (attempt < 2) delay(120L)
            }
            if (validCapture != null) {
                vm.openSmartSelectWithBitmap(validCapture!!)
            } else {
                vm.openOverlay(ActiveOverlay.SmartSelect)
                vm.emitToast(copy.captureFailed)
            }
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        // Captureable Home Workspace Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    workspaceGraphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(workspaceGraphicsLayer)
                },
        ) {
            val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            WorkspaceBackdrop(
                backdropId = settings.backdropId,
                customBitmap = customBackdrop,
            )

            // Subtle ambient scrim so typography stays crisp on any photo/gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.22f),
                            )
                        )
                    )
            )

            // Daily Greeting & Date (no clock text on main interface)
            val cal = remember { Calendar.getInstance() }
            val greeting = when {
                cal.get(Calendar.HOUR_OF_DAY) < 12 -> copy.goodMorning
                cal.get(Calendar.HOUR_OF_DAY) < 17 -> copy.goodAfternoon
                else -> copy.goodEvening
            }
            val dateText = remember { SimpleDateFormat("EEEE, d MMM", Locale.ENGLISH).format(Date()) }
            val cardSurface = if (settings.useDarkUi) Color(0xFF102038).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.82f)
            val cardBorder = if (settings.useDarkUi) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.94f)
            val titleInk = if (settings.useDarkUi) Color(0xFFF2F7FF) else Color(0xFF0E1D33)
            val mutedInk = if (settings.useDarkUi) Color(0xFFA8BDD8) else Color(0xFF425773)
            val chipTint = if (settings.useDarkUi) Color.White.copy(alpha = 0.08f) else Color(0xFF0E1D33).copy(alpha = 0.06f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusTop + 12.dp, bottom = navBottom + 20.dp, start = 18.dp, end = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Clean Top Header Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.border(1.dp, Color.White.copy(0.42f), RoundedCornerShape(99.dp)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1CE8A8))
                                )
                                Text(
                                    copy.appName,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "• ${copy.offlineBadge}",
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }

                        Surface(
                            onClick = { vm.openOverlay(ActiveOverlay.Settings) },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.24f),
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(0.46f), CircleShape)
                                .testTag("home_settings_btn"),
                        ) {
                            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Settings, contentDescription = copy.settings, tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                        }
                    }

                    // Redesigned Frosted Workspace Hero Card (Clock-free, airy, refined depth)
                    Surface(
                        onClick = { vm.openOverlay(ActiveOverlay.NowBrief) },
                        shape = RoundedCornerShape(30.dp),
                        color = cardSurface,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.25.dp, cardBorder, RoundedCornerShape(30.dp))
                            .testTag("home_brief_card"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = if (settings.useDarkUi) 0.08f else 0.45f),
                                            Color.Transparent,
                                            Color(0xFF0A95FF).copy(alpha = 0.08f),
                                        )
                                    )
                                )
                                .padding(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = chipTint,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = titleInk, modifier = Modifier.size(13.dp))
                                            Text(
                                                dateText,
                                                color = titleInk,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = chipTint,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Outlined.BatteryStd, contentDescription = null, tint = titleInk, modifier = Modifier.size(15.dp))
                                            Text(
                                                "$battery%",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = titleInk,
                                            )
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = greeting,
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = titleInk,
                                    )
                                    Text(
                                        text = copy.briefTagline,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = mutedInk,
                                    )
                                }

                                // Balanced 3-column stat tiles
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HomeMetricTile(
                                        icon = Icons.Outlined.Description,
                                        value = notes.size.toString(),
                                        label = copy.notesCount,
                                        bg = chipTint,
                                        ink = titleInk,
                                        muted = mutedInk,
                                        modifier = Modifier.weight(1f),
                                    )
                                    HomeMetricTile(
                                        icon = Icons.Outlined.PhotoLibrary,
                                        value = savedClips.size.toString(),
                                        label = copy.clipsCount,
                                        bg = chipTint,
                                        ink = titleInk,
                                        muted = mutedInk,
                                        modifier = Modifier.weight(1f),
                                    )
                                    HomeMetricTile(
                                        icon = Icons.Rounded.AutoAwesome,
                                        value = events.size.toString(),
                                        label = copy.eventsToday,
                                        bg = chipTint,
                                        ink = titleInk,
                                        muted = mutedInk,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Unified Frosted Control Center Card (Home Screen Edge Panel + Instant Smart Select)
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = cardSurface,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.25.dp, cardBorder, RoundedCornerShape(28.dp))
                            .testTag("home_apply_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Row 1: Home Screen Edge Panel Status & Apply
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isOverlayRunning) Color(0xFF00B87C) else MaterialTheme.colorScheme.primary,
                                    ) {
                                        Icon(
                                            imageVector = if (isOverlayRunning) Icons.Rounded.CheckCircle else Icons.Outlined.Layers,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.padding(10.dp).size(20.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isOverlayRunning) copy.overlayActiveTitle else copy.overlayInactiveTitle,
                                            color = titleInk,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (isOverlayRunning) copy.overlayActiveDesc else copy.overlayInactiveDesc,
                                            color = mutedInk,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = { applyEdgePanelToHome() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).testTag("home_apply_overlay_btn"),
                                    ) {
                                        Text(if (isOverlayRunning) copy.reapply else copy.applyToHome)
                                    }
                                    if (isOverlayRunning) {
                                        OutlinedButton(
                                            onClick = { stopHomeEdgePanel() },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.testTag("home_stop_overlay_btn"),
                                        ) {
                                            Text(copy.stopOverlay, color = titleInk)
                                        }
                                    }
                                }
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                HorizontalDivider(color = titleInk.copy(alpha = 0.08f))

                                // Row 2: Instant Smart Select (Zero Video-Recording Popup)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (instantCaptureEnabled) {
                                            Color(0xFF00B87C).copy(alpha = 0.16f)
                                        } else {
                                            Color(0xFF0A95FF).copy(alpha = 0.14f)
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CropFree,
                                            contentDescription = null,
                                            tint = if (instantCaptureEnabled) Color(0xFF009968) else Color(0xFF0A7CE0),
                                            modifier = Modifier.padding(10.dp).size(20.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = copy.instantCaptureTitle,
                                            color = titleInk,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (instantCaptureEnabled) {
                                                copy.instantCaptureActiveDesc
                                            } else {
                                                copy.instantCaptureInactiveDesc
                                            },
                                            color = mutedInk,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                        )
                                    }
                                    if (instantCaptureEnabled) {
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = Color(0xFF00B87C).copy(alpha = 0.16f),
                                        ) {
                                            Text(
                                                text = copy.instantCaptureReady,
                                                color = Color(0xFF008F61),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = { openInstantCaptureSetup() },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF)),
                                            modifier = Modifier.testTag("home_instant_capture_btn"),
                                        ) {
                                            Text(copy.enableInstantCapture, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom frosted dock with swipe/tap open hint + 2 quick offline tools
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    var hintDragSum by remember { mutableFloatStateOf(0f) }
                    Surface(
                        onClick = {
                            if (settings.hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            vm.openPanel()
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.26f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(1.2.dp, Color.White.copy(0.62f), RoundedCornerShape(99.dp))
                            .pointerInput(settings.panelOnRight) {
                                detectHorizontalDragGestures(
                                    onDragStart = { hintDragSum = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        hintDragSum += dragAmount
                                        if (kotlin.math.abs(hintDragSum) > 28f) {
                                            if (settings.hapticEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            vm.openPanel()
                                            hintDragSum = 0f
                                        }
                                    },
                                )
                            }
                            .testTag("home_open_panel_hint"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                if (settings.panelOnRight) Icons.Rounded.SwipeLeft else Icons.Rounded.SwipeRight,
                                contentDescription = copy.openPanel,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = copy.swipeHint,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = cardSurface,
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.25.dp, cardBorder, RoundedCornerShape(30.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            DockQuickTile(EdgeFlowRepository.KEY_SMART_SELECT, copy.smartSelect, titleInk) {
                                captureWorkspaceAndOpenSmartSelect()
                            }
                            DockQuickTile(EdgeFlowRepository.KEY_CREATIVE_STUDIO, copy.creativeStudio, titleInk) {
                                vm.openStudioWithBackground(null)
                            }
                        }
                    }
                }
            }

            // Floating Draggable Pinned Smart Select Clips right on Home!
            pinnedClips.forEach { clip ->
                PinnedFloatingClipCard(
                    clip = clip,
                    containerW = containerW,
                    containerH = containerH,
                    onMoveFinished = { nx, ny -> vm.updateClipPinOffset(clip.id, nx, ny) },
                    onUnpin = { vm.toggleClipPinned(clip.id, false) },
                )
            }
        }

        // Slide-Out Frosted Glass Edge Panel + Handle (always accessible over Home)
        if (activeOverlay == ActiveOverlay.None) {
            EdgePanelOverlay(
                isOpen = isPanelOpen,
                settings = settings,
                copy = copy,
                shortcuts = shortcuts,
                installedApps = installedApps,
                onOpen = { vm.openPanel() },
                onClose = { vm.closePanel() },
                onShortcutClick = { shortcut ->
                    if (shortcut.itemKey == EdgeFlowRepository.KEY_SMART_SELECT) {
                        captureWorkspaceAndOpenSmartSelect()
                    } else {
                        vm.launchShortcut(shortcut)
                    }
                },
                onOpenAllApps = { vm.openOverlay(ActiveOverlay.AllApps) },
                onOpenEditPanel = { vm.openOverlay(ActiveOverlay.EditPanel) },
                onOpenSettings = { vm.openOverlay(ActiveOverlay.Settings) },
                onUpdateSettings = { vm.updateSettings(it) },
            )
        }

        // Fullscreen Smooth Animated Tool Overlays
        AnimatedContent(
            targetState = activeOverlay,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "activeOverlay",
        ) { screen ->
            when (screen) {
                ActiveOverlay.None -> Unit
                ActiveOverlay.SmartSelect -> SmartSelectOverlay(
                    sourceBitmap = smartSelectSrc,
                    copy = copy,
                    isBusy = isBusy,
                    gifPreviewBytes = gifPreviewBytes,
                    onClose = { vm.closeOverlay() },
                    onEditAnnotated = { cropped -> vm.openStudioWithBackground(cropped) },
                    onPinClip = { cropped -> vm.saveBitmapClip(cropped, title = copy.smartSelect, pinOnHome = true, exportToGallery = false) },
                    onCopyClip = { cropped -> vm.copyBitmapToClipboard(cropped) },
                    onShareClip = { cropped -> vm.shareBitmap(cropped) },
                    onSaveClip = { cropped -> vm.saveBitmapClip(cropped, title = copy.smartSelect, pinOnHome = false, exportToGallery = true) },
                    onSetWallpaper = { cropped, flags -> vm.setWallpaperFromBitmap(cropped, flags) },
                    onGenerateGif = { cropped, eff, saveNow -> vm.createGifFromBitmap(cropped, eff, saveNow) },
                    onShareGif = { bytes -> vm.shareGifBytes(bytes) },
                    onClearGifPreview = { vm.clearGifPreview() },
                    onPickPhoto = {
                        pickPhotoForSmartSelect.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
                ActiveOverlay.NowBrief -> NowBriefSheet(
                    copy = copy,
                    batteryPercent = battery,
                    notes = notes,
                    clipsCount = savedClips.size,
                    events = events,
                    onClose = { vm.closeOverlay() },
                    onOpenSmartSelect = { captureWorkspaceAndOpenSmartSelect() },
                    onOpenNotes = { vm.openOverlay(ActiveOverlay.Notes) },
                    onOpenCalendar = { vm.openOverlay(ActiveOverlay.Calendar) },
                )
                ActiveOverlay.CreativeStudio -> CreativeStudioScreen(
                    backgroundBitmap = studioBg,
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onSave = { bmp -> vm.saveBitmapClip(bmp, title = copy.creativeStudio, pinOnHome = false, exportToGallery = true) },
                    onPin = { bmp -> vm.saveBitmapClip(bmp, title = copy.creativeStudio, pinOnHome = true, exportToGallery = false) },
                    onShare = { bmp -> vm.shareBitmap(bmp) },
                )
                ActiveOverlay.Interpreter -> InterpreterScreen(
                    phrases = phrases,
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onAddPhrase = { vm.savePhrase(it) },
                    onToggleFavorite = { vm.togglePhraseFavorite(it) },
                    onDeletePhrase = { vm.deletePhrase(it) },
                    onToast = { vm.emitToast(it) },
                )
                ActiveOverlay.Notes -> NotesScreen(
                    notes = notes,
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onSaveNote = { vm.saveNote(it) },
                    onDeleteNote = { vm.deleteNote(it) },
                )
                ActiveOverlay.Gallery -> GalleryVaultScreen(
                    clips = savedClips,
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onPickPhotoForSmartSelect = {
                        pickPhotoForSmartSelect.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOpenClipInSmartSelect = { bmp -> vm.openSmartSelectWithBitmap(bmp) },
                    onTogglePin = { clip -> vm.toggleClipPinned(clip.id, !clip.isPinnedOnHome) },
                    onDeleteClip = { clip -> vm.deleteClip(clip) },
                )
                ActiveOverlay.Clock -> ClockScreen(
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                )
                ActiveOverlay.Calendar -> CalendarScreen(
                    events = events,
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onAddEvent = { vm.saveEvent(it) },
                    onDeleteEvent = { vm.deleteEvent(it) },
                )
                ActiveOverlay.Calculator -> CalculatorScreen(
                    copy = copy,
                    isGujarati = settings.languageCode == "gu",
                    hapticEnabled = settings.hapticEnabled,
                    onClose = { vm.closeOverlay() },
                    onToast = { vm.emitToast(it) },
                )
                ActiveOverlay.AllApps -> AllAppsDrawerScreen(
                    installedApps = installedApps,
                    pinnedPackages = shortcuts.mapNotNull { it.packageName }.toSet(),
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onLaunchApp = { pkg -> vm.launchDeviceApp(pkg) },
                    onTogglePinApp = { app -> vm.toggleAppInPanel(app) },
                )
                ActiveOverlay.EditPanel -> EditPanelScreen(
                    shortcuts = shortcuts,
                    copy = copy,
                    onClose = { vm.closeOverlay() },
                    onToggleEnabled = { vm.toggleShortcutEnabled(it) },
                    onMoveShortcut = { list, from, to -> vm.moveShortcut(list, from, to) },
                    onDeleteAppShortcut = { vm.deleteAppShortcut(it) },
                    onOpenAllApps = { vm.openOverlay(ActiveOverlay.AllApps) },
                )
                ActiveOverlay.Settings -> SettingsScreen(
                    settings = settings,
                    copy = copy,
                    isOverlayRunning = isOverlayRunning,
                    instantCaptureEnabled = instantCaptureEnabled,
                    onEnableInstantCapture = { openInstantCaptureSetup() },
                    onApplyOverlay = { applyEdgePanelToHome() },
                    onStopOverlay = { stopHomeEdgePanel() },
                    onClose = { vm.closeOverlay() },
                    onUpdateSettings = { vm.updateSettings(it) },
                    onPickCustomBackdrop = {
                        pickPhotoForBackdrop.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
            }
        }

        if (showOverlayPermDialog) {
            AlertDialog(
                onDismissRequest = { showOverlayPermDialog = false },
                title = { Text(copy.overlayPermTitle) },
                text = { Text(copy.overlayPermDesc) },
                confirmButton = {
                    Button(
                        onClick = {
                            showOverlayPermDialog = false
                            pendingApplyOnResume = true
                            val permIntent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            )
                            context.startActivity(permIntent)
                        },
                        modifier = Modifier.testTag("overlay_perm_allow_btn"),
                    ) {
                        Text(copy.allowPermission)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showOverlayPermDialog = false }) {
                        Text(copy.cancel)
                    }
                },
            )
        }

        if (showInstantCaptureDialog) {
            AlertDialog(
                onDismissRequest = { showInstantCaptureDialog = false },
                title = { Text(copy.instantCaptureTitle) },
                text = { Text(copy.instantCaptureSetupHint) },
                confirmButton = {
                    Button(
                        onClick = {
                            showInstantCaptureDialog = false
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                        },
                        modifier = Modifier.testTag("instant_capture_open_settings_btn"),
                    ) {
                        Text(copy.openSettingsBtn)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showInstantCaptureDialog = false }) {
                        Text(copy.cancel)
                    }
                },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBottom + 24.dp),
        )
    }
}

@Composable
private fun HomeMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    bg: Color,
    ink: Color,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = ink.copy(alpha = 0.78f), modifier = Modifier.size(16.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
        Text(
            text = label,
            color = muted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DockQuickTile(
    itemKey: String,
    label: String,
    labelColor: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        EdgeShortcutSquircle(itemKey = itemKey, size = 48.dp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = labelColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PinnedFloatingClipCard(
    clip: SavedClipEntity,
    containerW: Float,
    containerH: Float,
    onMoveFinished: (Float, Float) -> Unit,
    onUnpin: () -> Unit,
) {
    var bmp by remember(clip.filePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(clip.filePath) {
        bmp = MediaUtils.loadBitmapFromFile(clip.filePath, maxSize = 480)
    }
    var offsetX by remember(clip.id) { mutableFloatStateOf(clip.pinOffsetX * containerW) }
    var offsetY by remember(clip.id) { mutableFloatStateOf(clip.pinOffsetY * containerH) }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(148.dp)
            .shadow(14.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(2.dp, Color(0xFF00B4FF), RoundedCornerShape(20.dp))
            .pointerInput(clip.id, containerW, containerH) {
                detectDragGestures(
                    onDrag = { change, drag ->
                        change.consume()
                        offsetX = (offsetX + drag.x).coerceIn(0f, (containerW - 150f).coerceAtLeast(0f))
                        offsetY = (offsetY + drag.y).coerceIn(40f, (containerH - 180f).coerceAtLeast(40f))
                    },
                    onDragEnd = {
                        onMoveFinished(offsetX / containerW, offsetY / containerH)
                    },
                )
            },
    ) {
        bmp?.let { loaded ->
            Image(
                bitmap = remember(loaded) { loaded.asImageBitmap() },
                contentDescription = clip.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            )
        }
        IconButton(
            onClick = onUnpin,
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Unpin", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}
