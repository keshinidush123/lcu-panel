package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.util.AppCopy

private data class DrawStroke(
    val points: List<Pair<Float, Float>>, // normalized 0..1
    val color: Color,
    val widthDp: Float,
)

private val BrushPalette = listOf(
    Color(0xFF0D8EFF),
    Color(0xFF10D8A6),
    Color(0xFFF04A4F),
    Color(0xFFFFB020),
    Color(0xFF7A6BFF),
    Color(0xFF14243B),
    Color(0xFFFFFFFF),
)

@Composable
fun CreativeStudioScreen(
    backgroundBitmap: Bitmap?,
    copy: AppCopy,
    onClose: () -> Unit,
    onSave: (Bitmap) -> Unit,
    onPin: (Bitmap) -> Unit,
    onShare: (Bitmap) -> Unit,
) {
    BackHandler { onClose() }

    val strokes = remember { mutableStateListOf<DrawStroke>() }
    val undoneStrokes = remember { mutableStateListOf<DrawStroke>() }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var brushColor by remember { mutableStateOf(BrushPalette.first()) }
    var brushWidth by remember { mutableFloatStateOf(7f) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    fun renderCanvasBitmap(widthPx: Int, heightPx: Int): Bitmap {
        val out = Bitmap.createBitmap(
            widthPx.coerceIn(320, 1440),
            heightPx.coerceIn(320, 1800),
            Bitmap.Config.ARGB_8888,
        )
        val c = AndroidCanvas(out)
        if (backgroundBitmap != null) {
            c.drawBitmap(
                Bitmap.createScaledBitmap(backgroundBitmap, out.width, out.height, true),
                0f, 0f, null,
            )
        } else {
            c.drawColor(android.graphics.Color.WHITE)
        }
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        val densityScale = out.width / 360f
        strokes.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            paint.color = stroke.color.toArgb()
            paint.strokeWidth = stroke.widthDp * densityScale
            val path = AndroidPath()
            path.moveTo(stroke.points.first().first * out.width, stroke.points.first().second * out.height)
            for (i in 1 until stroke.points.size) {
                path.lineTo(stroke.points[i].first * out.width, stroke.points[i].second * out.height)
            }
            c.drawPath(path, paint)
        }
        return out
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop, bottom = navBottom)
            .testTag("creative_studio_screen"),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("studio_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
                }
                Text(copy.creativeStudio, style = MaterialTheme.typography.titleLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) {
                            undoneStrokes.add(strokes.removeAt(strokes.lastIndex))
                        }
                    },
                    enabled = strokes.isNotEmpty(),
                    modifier = Modifier.testTag("studio_undo_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = copy.undo)
                }
                IconButton(
                    onClick = {
                        if (undoneStrokes.isNotEmpty()) {
                            strokes.add(undoneStrokes.removeAt(undoneStrokes.lastIndex))
                        }
                    },
                    enabled = undoneStrokes.isNotEmpty(),
                    modifier = Modifier.testTag("studio_redo_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = copy.redo)
                }
                IconButton(
                    onClick = {
                        strokes.clear()
                        undoneStrokes.clear()
                    },
                    modifier = Modifier.testTag("studio_clear_btn"),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = copy.clear)
                }
            }
        }

        // Drawing Canvas Card
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .shadow(10.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(Color.White),
        ) {
            val cw = constraints.maxWidth.coerceAtLeast(1)
            val ch = constraints.maxHeight.coerceAtLeast(1)

            if (backgroundBitmap != null) {
                Image(
                    bitmap = remember(backgroundBitmap) { backgroundBitmap.asImageBitmap() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(brushColor, brushWidth) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints = listOf((start.x / cw) to (start.y / ch))
                                undoneStrokes.clear()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + ((change.position.x / cw) to (change.position.y / ch))
                            },
                            onDragEnd = {
                                if (activePoints.size >= 2) {
                                    strokes.add(DrawStroke(activePoints, brushColor, brushWidth))
                                }
                                activePoints = emptyList()
                            },
                            onDragCancel = { activePoints = emptyList() },
                        )
                    },
            ) {
                fun drawSingle(stroke: DrawStroke) {
                    if (stroke.points.size < 2) return
                    val path = Path().apply {
                        moveTo(stroke.points.first().first * size.width, stroke.points.first().second * size.height)
                        for (i in 1 until stroke.points.size) {
                            lineTo(stroke.points[i].first * size.width, stroke.points[i].second * size.height)
                        }
                    }
                    drawPath(
                        path = path,
                        color = stroke.color,
                        style = Stroke(width = stroke.widthDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                strokes.forEach(::drawSingle)
                if (activePoints.size >= 2) {
                    drawSingle(DrawStroke(activePoints, brushColor, brushWidth))
                }
            }

            // Export Actions Floating Pill inside bottom corner
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = { onPin(renderCanvasBitmap(cw, ch)) }, modifier = Modifier.testTag("studio_pin_btn")) {
                        Icon(Icons.Outlined.PushPin, contentDescription = copy.pinToPanel)
                    }
                    IconButton(onClick = { onShare(renderCanvasBitmap(cw, ch)) }, modifier = Modifier.testTag("studio_share_btn")) {
                        Icon(Icons.Outlined.Share, contentDescription = copy.share)
                    }
                    IconButton(onClick = { onSave(renderCanvasBitmap(cw, ch)) }, modifier = Modifier.testTag("studio_save_btn")) {
                        Icon(Icons.Outlined.Download, contentDescription = copy.save)
                    }
                }
            }
        }

        // Brush Controls
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrushPalette.forEach { color ->
                        val selected = color == brushColor
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { brushColor = color },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 34.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 3.dp else 1.5.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(0.4f),
                                        shape = CircleShape,
                                    )
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(copy.strokeSize, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(84.dp))
                    Slider(
                        value = brushWidth,
                        onValueChange = { brushWidth = it },
                        valueRange = 2f..22f,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${brushWidth.toInt()}dp", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
