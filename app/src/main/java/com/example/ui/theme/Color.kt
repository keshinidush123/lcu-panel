package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Brand Accents
val SkyBlue = Color(0xFF0D8EFF)
val SkyBlueDark = Color(0xFF0064D2)
val MintTeal = Color(0xFF00C4A7)
val EmeraldGlow = Color(0xFF10D8A6)
val CyanGlow = Color(0xFF00B4FF)
val IrisMist = Color(0xFF7A6BFF)

// Tool Icon Colors
val SmartSelectBlue = Color(0xFF1094F6)
val NotesRed = Color(0xFFF04A4F)
val GalleryPink = Color(0xFFF0559B)
val GalleryOrange = Color(0xFFFF8F42)
val CalendarTeal = Color(0xFF00B5C8)
val BriefTeal = Color(0xFF28BFA2)
val BriefLime = Color(0xFF9DE37D)
val InterpreterBlue = Color(0xFF1298F5)
val InterpreterCyan = Color(0xFF28D0D8)
val StudioPurple = Color(0xFF5D52E8)

// Light Glass & Neutral Surfaces
val FrostWhiteSurface = Color(0xFFEAF3FF)
val LightBg = Color(0xFFF4F7FC)
val LightCard = Color(0xFFFFFFFF)
val LightTextPrimary = Color(0xFF0E1A2B)
val LightTextSecondary = Color(0xFF4D607A)
val LightOutline = Color(0xFFD2E0F0)

// Dark Glass & Neutral Surfaces
val ObsidianBg = Color(0xFF0A1322)
val ObsidianSurface = Color(0xFF132238)
val ObsidianCard = Color(0xFF182A44)
val DarkTextPrimary = Color(0xFFF0F5FC)
val DarkTextSecondary = Color(0xFF9FB4CE)
val DarkOutline = Color(0xFF284060)

// Note Tag Palette
val NoteColors = listOf(
    0xFFFFFFFFL,
    0xFFFFF4D6L,
    0xFFDDF5FFL,
    0xFFE5FFECL,
    0xFFF2E8FFL,
    0xFFFFE6EBL,
)

// Panel Theme Presets
enum class PanelGlassStyle(
    val id: String,
    val labelEn: String,
    val labelGu: String,
    val surfaceColor: Color,
    val borderColor: Color,
    val textColor: Color,
    val dividerColor: Color,
    val handleColor: Color,
) {
    ICE_FROST(
        id = "ice_frost",
        labelEn = "Ice Frost",
        labelGu = "આઇસ ફ્રોસ્ટ",
        surfaceColor = Color(0xFFDCEBFF),
        borderColor = Color(0xFFFFFFFF),
        textColor = Color(0xFF14243B),
        dividerColor = Color(0xFF7B9CC2),
        handleColor = Color(0xFFEAF3FF),
    ),
    LAVENDER_GLASS(
        id = "lavender_glass",
        labelEn = "Lavender Glass",
        labelGu = "લેવેન્ડર ગ્લાસ",
        surfaceColor = Color(0xFFF1E6FB),
        borderColor = Color(0xFFFFFFFF),
        textColor = Color(0xFF2A1D3D),
        dividerColor = Color(0xFF9D82BA),
        handleColor = Color(0xFFF7EEFF),
    ),
    OCEAN_MIST(
        id = "ocean_mist",
        labelEn = "Ocean Mist",
        labelGu = "ઓશન મિસ્ટ",
        surfaceColor = Color(0xFFD8F3F1),
        borderColor = Color(0xFFFFFFFF),
        textColor = Color(0xFF0E2C30),
        dividerColor = Color(0xFF5FA3A8),
        handleColor = Color(0xFFE6FAF8),
    ),
    MIDNIGHT_DARK(
        id = "midnight_dark",
        labelEn = "Obsidian",
        labelGu = "ઓબ્સિડિયન",
        surfaceColor = Color(0xFF101D32),
        borderColor = Color(0xFF3E5E88),
        textColor = Color(0xFFF2F7FF),
        dividerColor = Color(0xFF6B8BB3),
        handleColor = Color(0xFF98B8E0),
    ),
    ;

    companion object {
        fun fromId(id: String): PanelGlassStyle = entries.firstOrNull { it.id == id } ?: ICE_FROST
    }
}
