package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EdgePanelSettings(
    val panelOnRight: Boolean = true,
    val glassStyleId: String = "ice_frost",
    val panelOpacity: Float = 0.88f,
    val panelWidthDp: Float = 104f,        // 78dp..150dp
    val panelHeightFraction: Float = 0.68f,// 0.34..0.88 of screen height
    val panelIconScale: Float = 1.0f,      // 0.78..1.25 scale for icons & labels
    val handleHeightFraction: Float = 0.16f, // relative to screen height
    val handleVerticalBias: Float = 0.36f, // 0f = top, 1f = bottom
    val handleThicknessDp: Float = 6f,
    val handleOpacity: Float = 0.72f,
    val hapticEnabled: Boolean = true,
    val autoCloseOnLaunch: Boolean = true,
    val languageCode: String = "en", // "en" or "gu"
    val backdropId: String = "aurora_blue", // preset or "custom"
    val customBackdropPath: String? = null,
    val useDarkUi: Boolean = false,
)

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("edgeflow_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<EdgePanelSettings> = _settings.asStateFlow()

    // Keeps in-app UI and EdgeOverlayService synced live across separate SettingsRepository instances
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val reloaded = load()
        if (reloaded != _settings.value) {
            _settings.value = reloaded
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    private fun load(): EdgePanelSettings = EdgePanelSettings(
        panelOnRight = prefs.getBoolean("panel_on_right", true),
        glassStyleId = prefs.getString("glass_style", "ice_frost") ?: "ice_frost",
        panelOpacity = prefs.getFloat("panel_opacity", 0.88f).coerceIn(0.25f, 0.98f),
        panelWidthDp = prefs.getFloat("panel_width_dp", 104f).coerceIn(78f, 150f),
        panelHeightFraction = prefs.getFloat("panel_height_frac", 0.68f).coerceIn(0.34f, 0.88f),
        panelIconScale = prefs.getFloat("panel_icon_scale", 1.0f).coerceIn(0.78f, 1.25f),
        handleHeightFraction = prefs.getFloat("handle_height", 0.16f).coerceIn(0.10f, 0.34f),
        handleVerticalBias = prefs.getFloat("handle_bias", 0.36f).coerceIn(0.05f, 0.90f),
        handleThicknessDp = prefs.getFloat("handle_thickness", 6f).coerceIn(4f, 12f),
        handleOpacity = prefs.getFloat("handle_opacity", 0.72f).coerceIn(0.20f, 1.0f),
        hapticEnabled = prefs.getBoolean("haptic", true),
        autoCloseOnLaunch = prefs.getBoolean("auto_close", true),
        languageCode = prefs.getString("lang", "en") ?: "en",
        backdropId = prefs.getString("backdrop_id", "aurora_blue") ?: "aurora_blue",
        customBackdropPath = prefs.getString("custom_backdrop", null),
        useDarkUi = prefs.getBoolean("dark_ui", false),
    )

    fun update(transform: (EdgePanelSettings) -> EdgePanelSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putBoolean("panel_on_right", next.panelOnRight)
            .putString("glass_style", next.glassStyleId)
            .putFloat("panel_opacity", next.panelOpacity.coerceIn(0.25f, 0.98f))
            .putFloat("panel_width_dp", next.panelWidthDp.coerceIn(78f, 150f))
            .putFloat("panel_height_frac", next.panelHeightFraction.coerceIn(0.34f, 0.88f))
            .putFloat("panel_icon_scale", next.panelIconScale.coerceIn(0.78f, 1.25f))
            .putFloat("handle_height", next.handleHeightFraction.coerceIn(0.10f, 0.34f))
            .putFloat("handle_bias", next.handleVerticalBias.coerceIn(0.05f, 0.90f))
            .putFloat("handle_thickness", next.handleThicknessDp.coerceIn(4f, 12f))
            .putFloat("handle_opacity", next.handleOpacity.coerceIn(0.20f, 1.0f))
            .putBoolean("haptic", next.hapticEnabled)
            .putBoolean("auto_close", next.autoCloseOnLaunch)
            .putString("lang", next.languageCode)
            .putString("backdrop_id", next.backdropId)
            .putString("custom_backdrop", next.customBackdropPath)
            .putBoolean("dark_ui", next.useDarkUi)
            .apply()
    }
}
