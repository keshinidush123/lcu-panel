package com.example.ui.screens

import android.app.WallpaperManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyBlue
import com.example.util.AppCopy
import com.example.util.GifEffect
import com.example.util.MediaUtils
import kotlin.math.abs

private enum class DragHandle { NONE, MOVE, TL, TR, BL, BR }

@Composable
fun SmartSelectOverlay(
    sourceBitmap: Bitmap?,
    copy: AppCopy,
    isBusy: Boolean,
    gifPreviewBytes: ByteArray?,
    onClose: () -> Unit,
    onEditAnnotated: (Bitmap) -> Unit,
    onPinClip: (Bitmap) -> Unit,
    onCopyClip: (Bitmap) -> Unit,
    onShareClip: (Bitmap) -> Unit,
    onSaveClip: (Bitmap) -> Unit,
    onSetWallpaper: (Bitmap, Int) -> Unit,
    onGenerateGif: (Bitmap, GifEffect, Boolean) -> Unit,
    onShareGif: (ByteArray) -> Unit,
    onClearGifPreview: () -> Unit,
    onPickPhoto: () -> Unit,
) {
    BackHandler { onClose() }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Normalized selection rect (0..1)
    var left by remember { mutableFloatStateOf(0.10f) }
    var top by remember { mutableFloatStateOf(0.20f) }
    var right by remember { mutableFloatStateOf(0.90f) }
    var bottom by remember { mutableFloatStateOf(0.76f) }

    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showGifStudio by remember { mutableStateOf(false) }
    var selectedGifEffect by remember { mutableStateOf(GifEffect.ZOOM) }

    val activeHandleState = remember { mutableStateOf(DragHandle.NONE) }
    var containerW by remember { mutableFloatStateOf(1f) }
    var containerH by remember { mutableFloatStateOf(1f) }

    fun cropCurrent(): Bitmap? {
        val src = sourceBitmap ?: return null
        return MediaUtils.cropBitmapMatchingCenterCrop(
            source = src,
            containerWidth = containerW,
            containerHeight = containerH,
            normLeft = left,
            normTop = top,
            normRight = right,
            normBottom = bottom,
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "selectGlow")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
        label = "glowAlpha",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (sourceBitmap != null) {
                    Color.Transparent
                } else {
                    Color(0xFF142842)
                }
            )
            .testTag("smart_select_overlay"),
    ) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        containerW = wPx
        containerH = hPx

        // Show captured background bitmap full-bleed with crisp original colors
        if (sourceBitmap != null) {
            Image(
                bitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A3A63), Color(0xFF0E6C9B), Color(0xFF144E63))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onPickPhoto,
                    modifier = Modifier.testTag("smart_select_empty_pick_btn"),
                ) {
                    Icon(Icons.Outlined.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(copy.pickPhotoHint)
                }
            }
        }

        // Dedicated offscreen dim veil with BlendMode.DstOut cutout (never renders black inside the selection)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            val l = left * size.width
            val t = top * size.height
            val r = right * size.width
            val b = bottom * size.height
            val cornerRadius = CornerRadius(28.dp.toPx())
            drawRect(color = Color.Black.copy(alpha = 0.36f))
            drawRoundRect(
                color = Color.Black,
                topLeft = Offset(l, t),
                size = Size(r - l, b - t),
                cornerRadius = cornerRadius,
                blendMode = BlendMode.DstOut,
            )
        }

        // Glowing corner brackets + drag hit target layer
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val nx = start.x / wPx
                            val ny = start.y / hPx
                            val tol = 0.085f
                            activeHandleState.value = when {
                                abs(nx - left) < tol && abs(ny - top) < tol -> DragHandle.TL
                                abs(nx - right) < tol && abs(ny - top) < tol -> DragHandle.TR
                                abs(nx - left) < tol && abs(ny - bottom) < tol -> DragHandle.BL
                                abs(nx - right) < tol && abs(ny - bottom) < tol -> DragHandle.BR
                                nx in left..right && ny in top..bottom -> DragHandle.MOVE
                                else -> DragHandle.NONE
                            }
                        },
                        onDragEnd = { activeHandleState.value = DragHandle.NONE },
                        onDragCancel = { activeHandleState.value = DragHandle.NONE },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / wPx
                            val dy = dragAmount.y / hPx
                            val minSize = 0.16f
                            when (activeHandleState.value) {
                                DragHandle.TL -> {
                                    left = (left + dx).coerceIn(0.03f, right - minSize)
                                    top = (top + dy).coerceIn(0.08f, bottom - minSize)
                                }
                                DragHandle.TR -> {
                                    right = (right + dx).coerceIn(left + minSize, 0.97f)
                                    top = (top + dy).coerceIn(0.08f, bottom - minSize)
                                }
                                DragHandle.BL -> {
                                    left = (left + dx).coerceIn(0.03f, right - minSize)
                                    bottom = (bottom + dy).coerceIn(top + minSize, 0.88f)
                                }
                                DragHandle.BR -> {
                                    right = (right + dx).coerceIn(left + minSize, 0.97f)
                                    bottom = (bottom + dy).coerceIn(top + minSize, 0.88f)
                                }
                                DragHandle.MOVE -> {
                                    val rw = right - left
                                    val rh = bottom - top
                                    val nl = (left + dx).coerceIn(0.03f, 0.97f - rw)
                                    val nt = (top + dy).coerceIn(0.08f, 0.88f - rh)
                                    left = nl
                                    top = nt
                                    right = nl + rw
                                    bottom = nt + rh
                                }
                                DragHandle.NONE -> Unit
                            }
                        },
                    )
                },
        ) {
            val l = left * size.width
            val t = top * size.height
            val r = right * size.width
            val b = bottom * size.height
            val cornerRadius = CornerRadius(28.dp.toPx())

            // Soft outer neon rim glow
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        SkyBlue.copy(alpha = glowAlpha * 0.5f),
                        CyanGlow.copy(alpha = glowAlpha * 0.5f),
                        EmeraldGlow.copy(alpha = glowAlpha * 0.5f),
                    ),
                    start = Offset(l, t),
                    end = Offset(r, b),
                ),
                topLeft = Offset(l, t),
                size = Size(r - l, b - t),
                cornerRadius = cornerRadius,
                style = Stroke(width = 7.dp.toPx()),
            )

            // Crisp white hairline border
            drawRoundRect(
                color = Color.White.copy(alpha = 0.88f),
                topLeft = Offset(l, t),
                size = Size(r - l, b - t),
                cornerRadius = cornerRadius,
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Prominent curved corner brackets (Cyan/Blue left, Teal/Emerald right)
            val arm = 34.dp.toPx()
            val cr = 28.dp.toPx()
            val handleWidth = 6.dp.toPx()

            fun drawBracket(x: Float, y: Float, dx: Float, dy: Float, color: Color) {
                val p = Path().apply {
                    moveTo(x, y + dy * arm)
                    lineTo(x, y + dy * cr)
                    quadraticTo(x, y, x + dx * cr, y)
                    lineTo(x + dx * arm, y)
                }
                drawPath(
                    p,
                    color = color,
                    style = Stroke(width = handleWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            drawBracket(l, t, 1f, 1f, Color(0xFF0A95FF))
            drawBracket(r, t, -1f, 1f, Color(0xFF00B8B8))
            drawBracket(l, b, 1f, -1f, Color(0xFF0099F5))
            drawBracket(r, b, -1f, -1f, Color(0xFF10D89B))
        }

        // Top Floating Action Pills (Screenshot #4: "Set as wallpaper" + "Create GIF" + Close)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = statusTop + 12.dp, start = 12.dp, end = 12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onClose,
                    shape = CircleShape,
                    color = Color(0xFFEAF3FF).copy(alpha = 0.90f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("smart_select_close_btn"),
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = copy.cancel, tint = Color(0xFF12233A))
                    }
                }

                // Crop dimensions badge
                val cw = ((right - left) * (sourceBitmap?.width ?: 1080)).toInt()
                val ch = ((bottom - top) * (sourceBitmap?.height ?: 2400)).toInt()
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xFF0E1D33).copy(alpha = 0.72f),
                ) {
                    Text(
                        text = "$cw × $ch",
                        color = Color.White,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                Surface(
                    onClick = onPickPhoto,
                    shape = CircleShape,
                    color = Color(0xFFEAF3FF).copy(alpha = 0.90f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("smart_select_pick_photo_btn"),
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Wallpaper, contentDescription = copy.pickPhoto, tint = Color(0xFF12233A))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FloatingActionPill(
                    icon = Icons.Outlined.Wallpaper,
                    label = copy.setAsWallpaper,
                    tag = "smart_select_wallpaper_btn",
                    onClick = { showWallpaperDialog = true },
                )
                FloatingActionPill(
                    icon = Icons.Outlined.GifBox,
                    label = copy.createGif,
                    tag = "smart_select_gif_btn",
                    onClick = { showGifStudio = true },
                )
            }
        }

        // Subtle helper hint
        Text(
            text = copy.dragToSelect,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBottom + 96.dp)
                .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(99.dp))
                .padding(horizontal = 14.dp, vertical = 5.dp),
        )

        // Bottom Frosted 5-Action Pill Toolbar (exact match to Screenshots #2 & #4)
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = Color(0xFFE6EEF7).copy(alpha = 0.86f),
            shadowElevation = 14.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBottom + 20.dp, start = 16.dp, end = 16.dp)
                .border(1.2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(99.dp))
                .testTag("smart_select_toolbar"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolbarCircleButton(Icons.Outlined.Edit, copy.editPanel, "ss_edit_btn") {
                    cropCurrent()?.let(onEditAnnotated)
                }
                ToolbarCircleButton(Icons.Outlined.PushPin, copy.pinToPanel, "ss_pin_btn") {
                    cropCurrent()?.let(onPinClip)
                }
                ToolbarCircleButton(Icons.Outlined.ContentCopy, copy.copiedToClipboard, "ss_copy_btn") {
                    cropCurrent()?.let(onCopyClip)
                }
                ToolbarCircleButton(Icons.Outlined.Share, copy.share, "ss_share_btn") {
                    cropCurrent()?.let(onShareClip)
                }
                ToolbarCircleButton(Icons.Outlined.Download, copy.save, "ss_save_btn") {
                    cropCurrent()?.let(onSaveClip)
                }
            }
        }

        AnimatedVisibility(
            visible = isBusy,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.72f)) {
                CircularProgressIndicator(
                    color = CyanGlow,
                    modifier = Modifier.padding(20.dp).size(32.dp),
                )
            }
        }
    }

    // Set as Wallpaper Dialog
    if (showWallpaperDialog) {
        val cropped = remember(sourceBitmap, left, top, right, bottom) { cropCurrent() }
        Dialog(onDismissRequest = { showWallpaperDialog = false }) {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(copy.setAsWallpaper, style = MaterialTheme.typography.titleLarge)
                    if (cropped != null) {
                        Button(
                            onClick = {
                                showWallpaperDialog = false
                                onSetWallpaper(cropped, -1)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("wp_canvas_btn"),
                        ) { Text(copy.wallpaperCanvas) }
                        OutlinedButton(
                            onClick = {
                                showWallpaperDialog = false
                                onSetWallpaper(cropped, WallpaperManager.FLAG_SYSTEM)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("wp_home_btn"),
                        ) { Text(copy.wallpaperHome) }
                        OutlinedButton(
                            onClick = {
                                showWallpaperDialog = false
                                onSetWallpaper(cropped, WallpaperManager.FLAG_LOCK)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("wp_lock_btn"),
                        ) { Text(copy.wallpaperLock) }
                        OutlinedButton(
                            onClick = {
                                showWallpaperDialog = false
                                onSetWallpaper(cropped, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("wp_both_btn"),
                        ) { Text(copy.wallpaperBoth) }
                    }
                }
            }
        }
    }

    // Offline Animated GIF Studio Dialog
    if (showGifStudio) {
        val cropped = remember(sourceBitmap, left, top, right, bottom) { cropCurrent() }
        Dialog(onDismissRequest = {
            showGifStudio = false
            onClearGifPreview()
        }) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SkyBlue)
                            Text(copy.gifStudioTitle, style = MaterialTheme.typography.titleLarge)
                        }
                        IconButton(onClick = {
                            showGifStudio = false
                            onClearGifPreview()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = copy.cancel)
                        }
                    }

                    // Live animated preview
                    val anim = rememberInfiniteTransition(label = "gifPreview")
                    val phase by anim.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
                        label = "gifPhase",
                    )
                    if (cropped != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF0A1628)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = remember(cropped) { cropped.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        when (selectedGifEffect) {
                                            GifEffect.ZOOM -> {
                                                val s = 1f + 0.16f * phase
                                                scaleX = s
                                                scaleY = s
                                            }
                                            GifEffect.PULSE -> {
                                                val s = 0.88f + 0.10f * phase
                                                scaleX = s
                                                scaleY = s
                                            }
                                            GifEffect.SHIMMER -> alpha = 0.84f + 0.16f * phase
                                            GifEffect.SLIDE -> translationX = (phase - 0.5f) * 38f
                                        }
                                    },
                            )
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    "GIF",
                                    color = CyanGlow,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    // Effect chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GifEffect.entries.take(2).forEach { eff ->
                            FilterChip(
                                selected = selectedGifEffect == eff,
                                onClick = { selectedGifEffect = eff },
                                label = { Text(if (eff == GifEffect.ZOOM) copy.gifEffectZoom else copy.gifEffectPulse, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GifEffect.entries.drop(2).forEach { eff ->
                            FilterChip(
                                selected = selectedGifEffect == eff,
                                onClick = { selectedGifEffect = eff },
                                label = { Text(if (eff == GifEffect.SHIMMER) copy.gifEffectShimmer else copy.gifEffectSlide, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (gifPreviewBytes != null) {
                            OutlinedButton(
                                onClick = { onShareGif(gifPreviewBytes) },
                                modifier = Modifier.weight(1f).testTag("gif_share_btn"),
                            ) { Text(copy.share) }
                        }
                        Button(
                            onClick = {
                                if (cropped != null) {
                                    onGenerateGif(cropped, selectedGifEffect, true)
                                }
                            },
                            enabled = !isBusy && cropped != null,
                            modifier = Modifier.weight(1f).testTag("gif_save_btn"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Text(copy.generateAndSave)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingActionPill(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = Color(0xFFEAF3FF).copy(alpha = 0.90f),
        shadowElevation = 8.dp,
        modifier = Modifier
            .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(99.dp))
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF14243B), modifier = Modifier.size(18.dp))
            Text(
                text = label,
                color = Color(0xFF14243B),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ToolbarCircleButton(
    icon: ImageVector,
    desc: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.94f))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = Color(0xFF14243B), modifier = Modifier.size(21.dp))
    }
}
