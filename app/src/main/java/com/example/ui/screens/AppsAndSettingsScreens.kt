package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EdgePanelSettings
import com.example.data.PanelShortcutEntity
import com.example.ui.components.BackdropPreset
import com.example.ui.components.EdgeShortcutSquircle
import com.example.ui.components.localizedShortcutLabel
import com.example.ui.theme.PanelGlassStyle
import com.example.util.AppCopy
import com.example.util.InstalledAppInfo

@Composable
fun AllAppsDrawerScreen(
    installedApps: List<InstalledAppInfo>,
    pinnedPackages: Set<String>,
    copy: AppCopy,
    onClose: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onTogglePinApp: (InstalledAppInfo) -> Unit,
) {
    BackHandler { onClose() }
    var search by remember { mutableStateOf("") }
    val filtered = remember(installedApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) installedApps else installedApps.filter { it.label.lowercase().contains(q) }
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop)
            .testTag("all_apps_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("all_apps_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
            }
            Text(copy.allApps, style = MaterialTheme.typography.titleLarge)
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(copy.search) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        )

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(copy.noApps, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = navBottom + 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val isPinned = app.packageName in pinnedPackages
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onLaunchApp(app.packageName) }
                            .padding(vertical = 4.dp),
                    ) {
                        Box {
                            EdgeShortcutSquircle(itemKey = "app_${app.packageName}", size = 54.dp, appDrawable = app.icon)
                            Surface(
                                onClick = { onTogglePinApp(app) },
                                shape = CircleShape,
                                color = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isPinned) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = copy.pinToPanel,
                                        tint = if (isPinned) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditPanelScreen(
    shortcuts: List<PanelShortcutEntity>,
    copy: AppCopy,
    onClose: () -> Unit,
    onToggleEnabled: (PanelShortcutEntity) -> Unit,
    onMoveShortcut: (List<PanelShortcutEntity>, Int, Int) -> Unit,
    onDeleteAppShortcut: (PanelShortcutEntity) -> Unit,
    onOpenAllApps: () -> Unit,
) {
    BackHandler { onClose() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tools = remember(shortcuts) { shortcuts.filter { it.category == "TOOL" }.sortedBy { it.sortOrder } }
    val builtins = remember(shortcuts) { shortcuts.filter { it.category != "TOOL" }.sortedBy { it.sortOrder } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop)
            .testTag("edit_panel_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("edit_panel_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
                }
                Text(copy.editPanel, style = MaterialTheme.typography.titleLarge)
            }
            OutlinedButton(onClick = onOpenAllApps, modifier = Modifier.padding(end = 12.dp)) {
                Text(copy.allApps)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = navBottom + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text(copy.quickLaunch, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
            itemsIndexed(tools, key = { _, item -> item.id }) { idx, item ->
                ShortcutEditRow(
                    item = item,
                    label = localizedShortcutLabel(item, copy),
                    canMoveUp = idx > 0,
                    canMoveDown = idx < tools.lastIndex,
                    onMoveUp = { onMoveShortcut(tools, idx, idx - 1) },
                    onMoveDown = { onMoveShortcut(tools, idx, idx + 1) },
                    onToggle = { onToggleEnabled(item) },
                    onDelete = null,
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("${copy.notes} • ${copy.allApps}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            itemsIndexed(builtins, key = { _, item -> item.id }) { idx, item ->
                ShortcutEditRow(
                    item = item,
                    label = localizedShortcutLabel(item, copy),
                    canMoveUp = idx > 0,
                    canMoveDown = idx < builtins.lastIndex,
                    onMoveUp = { onMoveShortcut(builtins, idx, idx - 1) },
                    onMoveDown = { onMoveShortcut(builtins, idx, idx + 1) },
                    onToggle = { onToggleEnabled(item) },
                    onDelete = if (item.category == "APP") ({ onDeleteAppShortcut(item) }) else null,
                )
            }
        }
    }
}

@Composable
private fun ShortcutEditRow(
    item: PanelShortcutEntity,
    label: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggle: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EdgeShortcutSquircle(itemKey = item.itemKey, size = 40.dp)
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                }
            }
            Switch(checked = item.isEnabled, onCheckedChange = { onToggle() })
        }
    }
}

@Composable
fun SettingsScreen(
    settings: EdgePanelSettings,
    copy: AppCopy,
    isOverlayRunning: Boolean,
    instantCaptureEnabled: Boolean,
    onEnableInstantCapture: () -> Unit,
    onApplyOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onClose: () -> Unit,
    onUpdateSettings: ((EdgePanelSettings) -> EdgePanelSettings) -> Unit,
    onPickCustomBackdrop: () -> Unit,
) {
    BackHandler { onClose() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isGu = settings.languageCode == "gu"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop)
            .testTag("settings_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("settings_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
            }
            Text(copy.settings, style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = navBottom + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Apply Edge Panel to Home Screen Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isOverlayRunning) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isOverlayRunning) Color(0xFF00B87C) else MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = if (isOverlayRunning) copy.overlayActiveTitle else copy.overlayInactiveTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (isOverlayRunning) copy.overlayActiveDesc else copy.overlayInactiveDesc,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        androidx.compose.material3.Button(
                            onClick = onApplyOverlay,
                            modifier = Modifier.weight(1f).testTag("settings_apply_overlay_btn"),
                        ) {
                            Text(if (isOverlayRunning) copy.reapply else copy.applyToHome)
                        }
                        if (isOverlayRunning) {
                            OutlinedButton(
                                onClick = onStopOverlay,
                                modifier = Modifier.testTag("settings_stop_overlay_btn"),
                            ) {
                                Text(copy.stopOverlay)
                            }
                        }
                    }
                }
            }

            // Instant Smart Select Card (Zero Video-Recording Popup)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (instantCaptureEnabled) Color(0xFF00B87C) else MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = copy.instantCaptureTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = if (instantCaptureEnabled) {
                                    copy.instantCaptureActiveDesc
                                } else {
                                    copy.instantCaptureInactiveDesc
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (instantCaptureEnabled) {
                            androidx.compose.material3.Surface(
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
                            androidx.compose.material3.Button(
                                onClick = onEnableInstantCapture,
                                modifier = Modifier.testTag("settings_instant_capture_btn"),
                            ) {
                                Text(copy.enableInstantCapture)
                            }
                        }
                    }
                }
            }

            // Language Card
            SettingsSectionCard(title = copy.language) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !isGu,
                        onClick = { onUpdateSettings { it.copy(languageCode = "en") } },
                        label = { Text("English") },
                        modifier = Modifier.weight(1f).testTag("lang_en_chip"),
                    )
                    FilterChip(
                        selected = isGu,
                        onClick = { onUpdateSettings { it.copy(languageCode = "gu") } },
                        label = { Text("ગુજરાતી") },
                        modifier = Modifier.weight(1f).testTag("lang_gu_chip"),
                    )
                }
            }

            // Edge Position
            SettingsSectionCard(title = copy.panelSide) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !settings.panelOnRight,
                        onClick = { onUpdateSettings { it.copy(panelOnRight = false) } },
                        label = { Text(copy.leftSide) },
                        modifier = Modifier.weight(1f).testTag("side_left_chip"),
                    )
                    FilterChip(
                        selected = settings.panelOnRight,
                        onClick = { onUpdateSettings { it.copy(panelOnRight = true) } },
                        label = { Text(copy.rightSide) },
                        modifier = Modifier.weight(1f).testTag("side_right_chip"),
                    )
                }
            }

            // Glass Style Presets
            SettingsSectionCard(title = copy.glassTheme) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PanelGlassStyle.entries.forEach { preset ->
                        val selected = settings.glassStyleId == preset.id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { onUpdateSettings { it.copy(glassStyleId = preset.id) } }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(preset.surfaceColor)
                                    .border(1.dp, Color.White, CircleShape)
                            )
                            Text(
                                text = if (isGu) preset.labelGu else preset.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Sliders: Panel Size, Length, Width, Transparency & Handle Customization
            SettingsSectionCard(title = copy.panelSizeSection) {
                LabeledSlider(
                    label = copy.panelOpacity,
                    value = settings.panelOpacity,
                    range = 0.25f..0.98f,
                    displayValue = "${(settings.panelOpacity * 100).toInt()}%",
                ) { v ->
                    onUpdateSettings { it.copy(panelOpacity = v) }
                }
                LabeledSlider(
                    label = copy.panelWidth,
                    value = settings.panelWidthDp,
                    range = 78f..150f,
                    displayValue = "${settings.panelWidthDp.toInt()}dp",
                ) { v ->
                    onUpdateSettings { it.copy(panelWidthDp = v) }
                }
                LabeledSlider(
                    label = copy.panelLength,
                    value = settings.panelHeightFraction,
                    range = 0.34f..0.88f,
                    displayValue = "${(settings.panelHeightFraction * 100).toInt()}%",
                ) { v ->
                    onUpdateSettings { it.copy(panelHeightFraction = v) }
                }
                LabeledSlider(
                    label = copy.panelIconSize,
                    value = settings.panelIconScale,
                    range = 0.78f..1.25f,
                    displayValue = "${(settings.panelIconScale * 100).toInt()}%",
                ) { v ->
                    onUpdateSettings { it.copy(panelIconScale = v) }
                }
                LabeledSlider(
                    label = copy.handleSize,
                    value = settings.handleHeightFraction,
                    range = 0.10f..0.34f,
                    displayValue = "${(settings.handleHeightFraction * 100).toInt()}%",
                ) { v ->
                    onUpdateSettings { it.copy(handleHeightFraction = v) }
                }
                LabeledSlider(
                    label = copy.handlePosition,
                    value = settings.handleVerticalBias,
                    range = 0.05f..0.90f,
                    displayValue = "${(settings.handleVerticalBias * 100).toInt()}%",
                ) { v ->
                    onUpdateSettings { it.copy(handleVerticalBias = v) }
                }
                LabeledSlider(
                    label = copy.handleThickness,
                    value = settings.handleThicknessDp,
                    range = 4f..12f,
                    displayValue = "${settings.handleThicknessDp.toInt()}dp",
                ) { v ->
                    onUpdateSettings { it.copy(handleThicknessDp = v) }
                }
                LabeledSlider(
                    label = copy.handleOpacity,
                    value = settings.handleOpacity,
                    range = 0.20f..1.0f,
                    displayValue = "${(settings.handleOpacity * 100).toInt()}%",
                ) { v ->
                    onUpdateSettings { it.copy(handleOpacity = v) }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        onUpdateSettings {
                            it.copy(
                                panelOpacity = 0.88f,
                                panelWidthDp = 104f,
                                panelHeightFraction = 0.68f,
                                panelIconScale = 1.0f,
                                handleHeightFraction = 0.16f,
                                handleThicknessDp = 6f,
                                handleOpacity = 0.72f,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("settings_reset_panel_size_btn"),
                ) {
                    Text(copy.resetDefaults)
                }
            }

            // Workspace Backdrop Picker
            SettingsSectionCard(title = copy.workspaceBackdrop) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    BackdropPreset.entries.forEach { bg ->
                        val selected = settings.backdropId == bg.id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { onUpdateSettings { it.copy(backdropId = bg.id) } }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(bg.previewColorA, bg.previewColorB)))
                            )
                            Text(
                                text = if (isGu) bg.labelGu else bg.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onPickCustomBackdrop,
                    modifier = Modifier.fillMaxWidth().testTag("settings_pick_backdrop_btn"),
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(copy.customPhoto)
                }
            }

            // Behavior Toggles
            SettingsSectionCard(title = copy.offlineBadge) {
                ToggleRow(copy.hapticFeedback, settings.hapticEnabled) { checked ->
                    onUpdateSettings { it.copy(hapticEnabled = checked) }
                }
                ToggleRow(copy.autoClose, settings.autoCloseOnLaunch) { checked ->
                    onUpdateSettings { it.copy(autoCloseOnLaunch = checked) }
                }
                ToggleRow(copy.darkMode, settings.useDarkUi) { checked ->
                    onUpdateSettings { it.copy(useDarkUi = checked) }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String = "${((value - range.start) / (range.endInclusive - range.start) * 100).toInt()}%",
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                displayValue,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
