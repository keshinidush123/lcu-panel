package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

enum class BackdropPreset(
    val id: String,
    val labelEn: String,
    val labelGu: String,
    val previewColorA: Color,
    val previewColorB: Color,
) {
    AURORA_BLUE("aurora_blue", "Aurora Sky", "ઓરોરા સ્કાય", Color(0xFF0A95FF), Color(0xFF66E0FF)),
    GEO_SUNSET("geo_sunset", "Geo Amber", "જિયો એમ્બર", Color(0xFFE7A227), Color(0xFF2E378F)),
    LAVENDER_DREAM("lavender_dream", "Soft Violet", "સોફ્ટ વાયોલેટ", Color(0xFFD6A4F5), Color(0xFF83B9FF)),
    OBSIDIAN_WAVE("obsidian_wave", "Deep Ocean", "ડીપ ઓશન", Color(0xFF0A1629), Color(0xFF105D86)),
    ;

    companion object {
        fun fromId(id: String): BackdropPreset = entries.firstOrNull { it.id == id } ?: AURORA_BLUE
    }
}

@Composable
fun WorkspaceBackdrop(
    backdropId: String,
    customBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (backdropId == "custom" && customBitmap != null) {
            val imageBitmap = remember(customBitmap) { customBitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (backdropId) {
                    "geo_sunset" -> {
                        // Inspired by attachment #4 geometric color-blocking
                        drawRect(color = Color(0xFFD2C3BD))
                        val amberPath = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(w * 0.42f, 0f)
                            lineTo(w * 0.85f, h * 0.56f)
                            lineTo(0f, h * 0.56f)
                            close()
                        }
                        drawPath(amberPath, color = Color(0xFFE3A02B))
                        val terracottaPath = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(w * 0.34f, 0f)
                            lineTo(w * 0.14f, h * 0.38f)
                            lineTo(0f, h * 0.38f)
                            close()
                        }
                        drawPath(terracottaPath, color = Color(0xFFAA683B))
                        drawRect(
                            color = Color(0xFF283593),
                            topLeft = Offset(0f, h * 0.56f),
                            size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.44f),
                        )
                        drawRect(
                            color = Color(0xFFBF6E3A),
                            topLeft = Offset(w * 0.72f, h * 0.56f),
                            size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.44f),
                        )
                        val diagonal = Path().apply {
                            moveTo(0f, h * 0.56f)
                            lineTo(w * 0.72f, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(diagonal, color = Color(0xFF3E4CC6))
                    }
                    "lavender_dream" -> {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFF3D9FA), Color(0xFFDCBAFF), Color(0xFFA5C8FF))
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFFFFF).copy(0.65f), Color.Transparent),
                                center = Offset(w * 0.22f, h * 0.24f),
                                radius = w * 0.7f,
                            ),
                            radius = w * 0.7f,
                            center = Offset(w * 0.22f, h * 0.24f),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFA5D8).copy(0.45f), Color.Transparent),
                                center = Offset(w * 0.85f, h * 0.72f),
                                radius = w * 0.65f,
                            ),
                            radius = w * 0.65f,
                            center = Offset(w * 0.85f, h * 0.72f),
                        )
                    }
                    "obsidian_wave" -> {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF06101F), Color(0xFF0C2240), Color(0xFF0B3C5D))
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF00D4FF).copy(0.28f), Color.Transparent),
                                center = Offset(w * 0.82f, h * 0.22f),
                                radius = w * 0.7f,
                            ),
                            radius = w * 0.7f,
                            center = Offset(w * 0.82f, h * 0.22f),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF5D52E8).copy(0.28f), Color.Transparent),
                                center = Offset(w * 0.15f, h * 0.78f),
                                radius = w * 0.75f,
                            ),
                            radius = w * 0.75f,
                            center = Offset(w * 0.15f, h * 0.78f),
                        )
                    }
                    else -> { // aurora_blue
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF072B6B), Color(0xFF0A66C2), Color(0xFF15A3C7), Color(0xFF56D6C2)),
                                start = Offset(0f, 0f),
                                end = Offset(w, h),
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF9BE7FF).copy(0.42f), Color.Transparent),
                                center = Offset(w * 0.16f, h * 0.14f),
                                radius = w * 0.85f,
                            ),
                            radius = w * 0.85f,
                            center = Offset(w * 0.16f, h * 0.14f),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF5D52E8).copy(0.30f), Color.Transparent),
                                center = Offset(w * 0.88f, h * 0.36f),
                                radius = w * 0.72f,
                            ),
                            radius = w * 0.72f,
                            center = Offset(w * 0.88f, h * 0.36f),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF0045B5).copy(0.34f), Color.Transparent),
                                center = Offset(w * 0.84f, h * 0.88f),
                                radius = w * 0.85f,
                            ),
                            radius = w * 0.85f,
                            center = Offset(w * 0.84f, h * 0.88f),
                        )
                    }
                }
            }
        }
    }
}
