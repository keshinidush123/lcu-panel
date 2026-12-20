package com.example.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.data.EdgeFlowRepository
import com.example.ui.theme.BriefLime
import com.example.ui.theme.BriefTeal
import com.example.ui.theme.CalendarTeal
import com.example.ui.theme.GalleryOrange
import com.example.ui.theme.GalleryPink
import com.example.ui.theme.InterpreterBlue
import com.example.ui.theme.InterpreterCyan
import com.example.ui.theme.NotesRed
import com.example.ui.theme.SmartSelectBlue
import com.example.ui.theme.StudioPurple
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EdgeShortcutSquircle(
    itemKey: String,
    size: Dp = 48.dp,
    appDrawable: Drawable? = null,
) {
    val shape = RoundedCornerShape(size * 0.30f)
    Box(
        modifier = Modifier
            .size(size)
            .shadow(elevation = 4.dp, shape = shape, clip = false, ambientColor = Color.Black.copy(0.20f))
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        when (itemKey) {
            EdgeFlowRepository.KEY_SMART_SELECT -> SmartSelectIconCanvas()
            EdgeFlowRepository.KEY_NOW_BRIEF -> NowBriefIconCanvas()
            EdgeFlowRepository.KEY_CREATIVE_STUDIO -> CreativeStudioIconCanvas()
            EdgeFlowRepository.KEY_INTERPRETER -> InterpreterIconCanvas()
            EdgeFlowRepository.KEY_NOTES -> NotesIconCanvas()
            EdgeFlowRepository.KEY_GALLERY -> GalleryIconCanvas()
            EdgeFlowRepository.KEY_CLOCK -> LiveClockIconCanvas()
            EdgeFlowRepository.KEY_CALENDAR -> LiveCalendarIconBox()
            EdgeFlowRepository.KEY_CALCULATOR -> CalculatorIconCanvas()
            else -> {
                if (appDrawable != null) {
                    val bmp = remember(appDrawable) {
                        runCatching { appDrawable.toBitmap(128, 128).asImageBitmap() }.getOrNull()
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        FallbackAppTile()
                    }
                } else {
                    FallbackAppTile()
                }
            }
        }
    }
}

@Composable
private fun SmartSelectIconCanvas() {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1AA6FF), SmartSelectBlue, Color(0xFF0A7CE0))
                )
            )
    ) {
        val stroke = size.width * 0.11f
        val pad = size.width * 0.24f
        val arm = size.width * 0.19f
        val r = size.width * 0.10f
        val c = Color.White

        fun drawCorner(x: Float, y: Float, dx: Float, dy: Float) {
            val path = Path().apply {
                moveTo(x, y + dy * arm)
                lineTo(x, y + dy * r)
                quadraticTo(x, y, x + dx * r, y)
                lineTo(x + dx * arm, y)
            }
            drawPath(path, color = c, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        drawCorner(pad, pad, 1f, 1f)
        drawCorner(size.width - pad, pad, -1f, 1f)
        drawCorner(pad, size.height - pad, 1f, -1f)
        drawCorner(size.width - pad, size.height - pad, -1f, -1f)
    }
}

@Composable
private fun NowBriefIconCanvas() {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BriefLime, Color(0xFF56C99E), BriefTeal)
                )
            )
    ) {
        val w = size.width
        val h = size.height
        // Soft rising sun dome
        drawCircle(
            color = Color.White.copy(alpha = 0.94f),
            radius = w * 0.24f,
            center = Offset(w * 0.5f, h * 0.56f),
        )
        // Horizon lines below sun
        val bandTop = h * 0.54f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF39BFAC), Color(0xFF1F9A96)),
                startY = bandTop,
                endY = h,
            ),
            topLeft = Offset(0f, bandTop),
            size = Size(w, h - bandTop),
        )
        drawLine(
            color = Color.White.copy(alpha = 0.85f),
            start = Offset(w * 0.2f, bandTop),
            end = Offset(w * 0.8f, bandTop),
            strokeWidth = w * 0.06f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(w * 0.3f, bandTop + h * 0.13f),
            end = Offset(w * 0.7f, bandTop + h * 0.13f),
            strokeWidth = w * 0.05f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun CreativeStudioIconCanvas() {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFECE9FF))
                )
            )
    ) {
        val w = size.width
        val h = size.height
        // Easel legs
        drawLine(Color(0xFF8A94B0), Offset(w * 0.36f, h * 0.65f), Offset(w * 0.28f, h * 0.84f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
        drawLine(Color(0xFF8A94B0), Offset(w * 0.64f, h * 0.65f), Offset(w * 0.72f, h * 0.84f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
        // Canvas board
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.2f, h * 0.2f),
            size = Size(w * 0.6f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.07f),
        )
        drawRoundRect(
            color = Color(0xFFC5CEE0),
            topLeft = Offset(w * 0.2f, h * 0.2f),
            size = Size(w * 0.6f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.07f),
            style = Stroke(width = w * 0.035f),
        )
        // Expressive gradient brushstroke
        val brushPath = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            quadraticTo(w * 0.40f, h * 0.24f, w * 0.50f, h * 0.45f)
            quadraticTo(w * 0.58f, h * 0.60f, w * 0.70f, h * 0.30f)
        }
        drawPath(
            brushPath,
            brush = Brush.linearGradient(listOf(StudioPurple, Color(0xFF1094F6), Color(0xFF10D8A6))),
            style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun InterpreterIconCanvas() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(InterpreterBlue, InterpreterCyan)
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize(0.56f)
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 6.dp)
                .background(Color.White, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "A",
                color = InterpreterBlue,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize(0.50f)
                .align(Alignment.TopEnd)
                .padding(end = 5.dp, top = 5.dp)
                .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "અ",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun NotesIconCanvas() {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFF5F5F), NotesRed)
                )
            )
    ) {
        val w = size.width
        val h = size.height
        // White notepad page
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.24f, h * 0.20f),
            size = Size(w * 0.54f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.08f),
        )
        // Spiral rings on left
        for (i in 0..3) {
            val ry = h * (0.31f + i * 0.13f)
            drawCircle(NotesRed.copy(alpha = 0.8f), radius = w * 0.042f, center = Offset(w * 0.24f, ry))
        }
        // Subtle fold corner
        val fold = Path().apply {
            moveTo(w * 0.62f, h * 0.80f)
            lineTo(w * 0.78f, h * 0.64f)
            lineTo(w * 0.78f, h * 0.80f)
            close()
        }
        drawPath(fold, color = Color(0xFFFFB5B7))
    }
}

@Composable
private fun GalleryIconCanvas() {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(GalleryPink, Color(0xFFE0488E), GalleryOrange)
                )
            )
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val petalOffset = size.width * 0.18f
        val petalR = size.width * 0.105f
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            val px = cx + (cos(angle) * petalOffset).toFloat()
            val py = cy + (sin(angle) * petalOffset).toFloat()
            drawCircle(
                color = Color.White.copy(alpha = if (i % 2 == 0) 0.96f else 0.80f),
                radius = petalR,
                center = Offset(px, py),
            )
        }
        drawCircle(color = GalleryPink.copy(alpha = 0.55f), radius = size.width * 0.085f, center = Offset(cx, cy))
    }
}

@Composable
private fun LiveClockIconCanvas() {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFEAEFF7))
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(color = Color.White, radius = size.width * 0.42f, center = Offset(cx, cy))
        // Subtle hour ticks
        for (i in 0 until 12) {
            val a = (i * 30.0 - 90.0) * PI / 180.0
            val r1 = size.width * 0.34f
            val r2 = size.width * 0.38f
            drawLine(
                color = Color(0xFFB4C0D3),
                start = Offset(cx + (cos(a) * r1).toFloat(), cy + (sin(a) * r1).toFloat()),
                end = Offset(cx + (cos(a) * r2).toFloat(), cy + (sin(a) * r2).toFloat()),
                strokeWidth = size.width * 0.025f,
                cap = StrokeCap.Round,
            )
        }
        val hourAngle = ((hour + minute / 60f) * 30f - 90f) * PI / 180.0
        val minAngle = (minute * 6f - 90f) * PI / 180.0
        val secAngle = (second * 6f - 90f) * PI / 180.0

        drawLine(
            color = Color(0xFF1A2538),
            start = Offset(cx, cy),
            end = Offset(cx + (cos(hourAngle) * size.width * 0.21f).toFloat(), cy + (sin(hourAngle) * size.width * 0.21f).toFloat()),
            strokeWidth = size.width * 0.065f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF344560),
            start = Offset(cx, cy),
            end = Offset(cx + (cos(minAngle) * size.width * 0.30f).toFloat(), cy + (sin(minAngle) * size.width * 0.30f).toFloat()),
            strokeWidth = size.width * 0.045f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = NotesRed,
            start = Offset(cx, cy),
            end = Offset(cx + (cos(secAngle) * size.width * 0.32f).toFloat(), cy + (sin(secAngle) * size.width * 0.32f).toFloat()),
            strokeWidth = size.width * 0.022f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = Color(0xFF1A2538), radius = size.width * 0.05f, center = Offset(cx, cy))
    }
}

@Composable
private fun LiveCalendarIconBox() {
    val cal = remember { Calendar.getInstance() }
    val dayShort = remember(cal) {
        cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.ENGLISH)
            ?.uppercase(Locale.ENGLISH) ?: "MON"
    }
    val dateNum = remember(cal) { cal.get(Calendar.DAY_OF_MONTH).toString() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CalendarTeal)
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dayShort,
                color = Color.White,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dateNum,
                color = Color(0xFF152234),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun CalculatorIconCanvas() {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFFFB020), Color(0xFFFF7A00))
                )
            )
    ) {
        val w = size.width
        val h = size.height
        val pad = w * 0.22f
        val arm = w * 0.14f
        val stroke = w * 0.085f
        val c = Color.White

        // Top-left: +
        val lx = pad + arm * 0.5f
        val ty = pad + arm * 0.5f
        drawLine(c, Offset(lx - arm / 2, ty), Offset(lx + arm / 2, ty), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(lx, ty - arm / 2), Offset(lx, ty + arm / 2), strokeWidth = stroke, cap = StrokeCap.Round)

        // Top-right: −
        val rx = w - pad - arm * 0.5f
        drawLine(c, Offset(rx - arm / 2, ty), Offset(rx + arm / 2, ty), strokeWidth = stroke, cap = StrokeCap.Round)

        // Bottom-left: ×
        val by = h - pad - arm * 0.5f
        val d = arm * 0.36f
        drawLine(c, Offset(lx - d, by - d), Offset(lx + d, by + d), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(lx + d, by - d), Offset(lx - d, by + d), strokeWidth = stroke, cap = StrokeCap.Round)

        // Bottom-right: = (soft white pill background highlight)
        drawLine(c, Offset(rx - arm / 2, by - arm * 0.24f), Offset(rx + arm / 2, by - arm * 0.24f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(rx - arm / 2, by + arm * 0.24f), Offset(rx + arm / 2, by + arm * 0.24f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun FallbackAppTile() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF4F8DFF), Color(0xFF28C3C8)))),
    )
}
