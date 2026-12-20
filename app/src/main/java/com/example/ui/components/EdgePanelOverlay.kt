package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EdgeFlowRepository
import com.example.data.EdgePanelSettings
import com.example.data.PanelShortcutEntity
import com.example.ui.theme.PanelGlassStyle
import com.example.util.AppCopy
import com.example.util.InstalledAppInfo
import kotlin.math.roundToInt

@Composable
fun EdgePanelOverlay(
    isOpen: Boolean,
    settings: EdgePanelSettings,
    copy: AppCopy,
    shortcuts: List<PanelShortcutEntity>,
    installedApps: List<InstalledAppInfo>,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onShortcutClick: (PanelShortcutEntity) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenEditPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateSettings: ((EdgePanelSettings) -> EdgePanelSettings) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val glass = remember(settings.glassStyleId) { PanelGlassStyle.fromId(settings.glassStyleId) }
    val onRight = settings.panelOnRight
    val tools = remember(shortcuts) { shortcuts.filter { it.category == "TOOL" && it.isEnabled }.sortedBy { it.sortOrder } }
    val items = remember(shortcuts) { shortcuts.filter { it.category != "TOOL" && it.isEnabled }.sortedBy { it.sortOrder } }
    val appIconMap = remember(installedApps) { installedApps.associateBy { it.packageName } }

    var dragAccum by remember { mutableFloatStateOf(0f) }
    var showQuickAdjust by remember(isOpen) { mutableStateOf(false) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenHeight = maxHeight

        // Dimmed tap-to-close scrim when open
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose,
                    )
                    .testTag("edge_panel_scrim")
            )
        }

        // Edge Handle (always docked on the chosen edge when closed)
        AnimatedVisibility(
            visible = !isOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (onRight) Alignment.TopEnd else Alignment.TopStart)
                .padding(top = statusTop + (screenHeight - statusTop - navBottom) * (settings.handleVerticalBias * 0.72f))
        ) {
            val handleHeight = (screenHeight * settings.handleHeightFraction).coerceIn(88.dp, 220.dp)
            val handleAlpha by animateFloatAsState(settings.handleOpacity, label = "handleAlpha")
            Box(
                modifier = Modifier
                    .width(48.dp) // 48dp accessible hit zone
                    .height(handleHeight)
                    .semantics { contentDescription = copy.openPanel }
                    .testTag("edge_panel_handle")
                    .pointerInput(onRight) {
                        dragAccum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccum += dragAmount
                                val threshold = 28f
                                val opened = if (onRight) dragAccum < -threshold else dragAccum > threshold
                                if (opened) {
                                    if (settings.hapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onOpen()
                                }
                            },
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (settings.hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onOpen()
                    },
                contentAlignment = if (onRight) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(settings.handleThicknessDp.dp.coerceIn(4.dp, 12.dp))
                        .fillMaxHeight()
                        .shadow(4.dp, RoundedCornerShape(99.dp))
                        .clip(RoundedCornerShape(99.dp))
                        .background(glass.handleColor.copy(alpha = handleAlpha))
                        .border(
                            width = 1.dp,
                            color = glass.borderColor.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(99.dp),
                        )
                )
            }
        }

        // Slide-out Frosted Glass Edge Panel + Floating Settings Gear (matching Screenshots #1 & #3)
        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetX = { full -> if (onRight) full + 80 else -full - 80 },
            ) + fadeIn(),
            exit = slideOutHorizontally(
                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                targetOffsetX = { full -> if (onRight) full + 80 else -full - 80 },
            ) + fadeOut(),
            modifier = Modifier
                .align(if (onRight) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    top = statusTop + 12.dp,
                    bottom = navBottom + 14.dp,
                    start = if (onRight) 0.dp else 10.dp,
                    end = if (onRight) 10.dp else 0.dp,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.pointerInput(onRight) {
                    var slideClose = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { slideClose = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            slideClose += dragAmount
                            val shouldClose = if (onRight) slideClose > 48f else slideClose < -48f
                            if (shouldClose) onClose()
                        },
                    )
                }
            ) {
                if (onRight) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        AnimatedVisibility(visible = showQuickAdjust) {
                            LiveQuickAdjustCard(
                                settings = settings,
                                copy = copy,
                                glass = glass,
                                onClose = { showQuickAdjust = false },
                                onUpdateSettings = onUpdateSettings,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FloatingPanelCircleButton(
                                icon = Icons.Rounded.Tune,
                                glass = glass,
                                opacity = settings.panelOpacity,
                                contentDesc = copy.adjustPanel,
                                tag = "edge_panel_adjust_btn",
                                highlighted = showQuickAdjust,
                                onClick = { showQuickAdjust = !showQuickAdjust },
                            )
                            FloatingPanelCircleButton(
                                icon = Icons.Rounded.Settings,
                                glass = glass,
                                opacity = settings.panelOpacity,
                                contentDesc = copy.settings,
                                tag = "edge_panel_settings_btn",
                                onClick = onOpenSettings,
                            )
                        }
                    }
                }

                // Vertical Frosted Panel Card (dynamic width, length, icon size & transparency!)
                val panelShape = RoundedCornerShape(28.dp)
                val panelMaxH = ((screenHeight - statusTop - navBottom - 32.dp) * settings.panelHeightFraction.coerceIn(0.34f, 0.88f))
                    .coerceAtLeast(220.dp)
                Box(
                    modifier = Modifier
                        .width(settings.panelWidthDp.dp.coerceIn(78.dp, 150.dp))
                        .heightIn(max = panelMaxH)
                        .shadow(
                            elevation = 16.dp,
                            shape = panelShape,
                            ambientColor = Color.Black.copy(0.22f),
                            spotColor = glass.textColor.copy(0.18f),
                        )
                        .clip(panelShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    glass.surfaceColor.copy(alpha = (settings.panelOpacity + 0.05f).coerceAtMost(0.98f)),
                                    glass.surfaceColor.copy(alpha = (settings.panelOpacity - 0.08f).coerceAtLeast(0.18f)),
                                    glass.surfaceColor.copy(alpha = settings.panelOpacity.coerceIn(0.22f, 0.98f)),
                                )
                            )
                        )
                        .border(
                            width = 1.25.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    glass.borderColor.copy(alpha = 0.85f),
                                    glass.borderColor.copy(alpha = 0.35f),
                                    glass.borderColor.copy(alpha = 0.70f),
                                )
                            ),
                            shape = panelShape,
                        )
                        .testTag("edge_panel_container")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            tools.forEach { tool ->
                                EdgePanelItemTile(
                                    item = tool,
                                    label = localizedShortcutLabel(tool, copy),
                                    textColor = glass.textColor,
                                    iconScale = settings.panelIconScale,
                                    appDrawable = null,
                                    onClick = {
                                        if (settings.hapticEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onShortcutClick(tool)
                                    },
                                )
                            }

                            if (tools.isNotEmpty() && items.isNotEmpty()) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .height(6.dp)
                                        .padding(vertical = 2.dp)
                                ) {
                                    drawLine(
                                        color = glass.dividerColor.copy(alpha = 0.55f),
                                        start = Offset(0f, size.height / 2f),
                                        end = Offset(size.width, size.height / 2f),
                                        strokeWidth = 2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f),
                                    )
                                }
                            }

                            items.forEach { item ->
                                EdgePanelItemTile(
                                    item = item,
                                    label = localizedShortcutLabel(item, copy),
                                    textColor = glass.textColor,
                                    iconScale = settings.panelIconScale,
                                    appDrawable = item.packageName?.let { appIconMap[it]?.icon },
                                    onClick = {
                                        if (settings.hapticEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onShortcutClick(item)
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Bottom action bar: All Apps (9-dots) + Edit Pencil
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onOpenAllApps,
                                modifier = Modifier.testTag("edge_panel_all_apps_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = copy.allApps,
                                    tint = glass.textColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenEditPanel,
                                modifier = Modifier.testTag("edge_panel_edit_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = copy.editPanel,
                                    tint = glass.textColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                if (!onRight) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        AnimatedVisibility(visible = showQuickAdjust) {
                            LiveQuickAdjustCard(
                                settings = settings,
                                copy = copy,
                                glass = glass,
                                onClose = { showQuickAdjust = false },
                                onUpdateSettings = onUpdateSettings,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FloatingPanelCircleButton(
                                icon = Icons.Rounded.Settings,
                                glass = glass,
                                opacity = settings.panelOpacity,
                                contentDesc = copy.settings,
                                tag = "edge_panel_settings_btn",
                                onClick = onOpenSettings,
                            )
                            FloatingPanelCircleButton(
                                icon = Icons.Rounded.Tune,
                                glass = glass,
                                opacity = settings.panelOpacity,
                                contentDesc = copy.adjustPanel,
                                tag = "edge_panel_adjust_btn",
                                highlighted = showQuickAdjust,
                                onClick = { showQuickAdjust = !showQuickAdjust },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EdgePanelItemTile(
    item: PanelShortcutEntity,
    label: String,
    textColor: Color,
    iconScale: Float,
    appDrawable: android.graphics.drawable.Drawable?,
    onClick: () -> Unit,
) {
    val scale = iconScale.coerceIn(0.78f, 1.25f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("edge_item_${item.itemKey}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EdgeShortcutSquircle(
            itemKey = item.itemKey,
            size = (50f * scale).dp,
            appDrawable = appDrawable,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = (10.5f * (0.9f + 0.1f * scale)).sp,
                lineHeight = 12.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FloatingPanelCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    glass: PanelGlassStyle,
    opacity: Float,
    contentDesc: String,
    tag: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (highlighted) {
            Color(0xFF0A84FF)
        } else {
            glass.surfaceColor.copy(alpha = (opacity + 0.10f).coerceIn(0.55f, 0.96f))
        },
        shadowElevation = 8.dp,
        modifier = Modifier
            .padding(bottom = 10.dp)
            .border(1.dp, glass.borderColor.copy(alpha = 0.78f), CircleShape)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (highlighted) Color.White else glass.textColor,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun LiveQuickAdjustCard(
    settings: EdgePanelSettings,
    copy: AppCopy,
    glass: PanelGlassStyle,
    onClose: () -> Unit,
    onUpdateSettings: ((EdgePanelSettings) -> EdgePanelSettings) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = glass.surfaceColor.copy(alpha = 0.95f),
        shadowElevation = 14.dp,
        modifier = Modifier
            .width(214.dp)
            .border(1.2.dp, glass.borderColor.copy(alpha = 0.9f), RoundedCornerShape(24.dp))
            .testTag("edge_quick_adjust_card"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = copy.adjustPanel,
                    color = glass.textColor,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = copy.cancel, tint = glass.textColor, modifier = Modifier.size(18.dp))
                }
            }
            CompactSliderRow(copy.panelOpacity, "${(settings.panelOpacity * 100).toInt()}%", settings.panelOpacity, 0.25f..0.98f, glass.textColor) { v ->
                onUpdateSettings { it.copy(panelOpacity = v) }
            }
            CompactSliderRow(copy.panelWidth, "${settings.panelWidthDp.toInt()}dp", settings.panelWidthDp, 78f..150f, glass.textColor) { v ->
                onUpdateSettings { it.copy(panelWidthDp = v) }
            }
            CompactSliderRow(copy.panelLength, "${(settings.panelHeightFraction * 100).toInt()}%", settings.panelHeightFraction, 0.34f..0.88f, glass.textColor) { v ->
                onUpdateSettings { it.copy(panelHeightFraction = v) }
            }
            CompactSliderRow(copy.panelIconSize, "${(settings.panelIconScale * 100).toInt()}%", settings.panelIconScale, 0.78f..1.25f, glass.textColor) { v ->
                onUpdateSettings { it.copy(panelIconScale = v) }
            }
            CompactSliderRow(copy.handleOpacity, "${(settings.handleOpacity * 100).toInt()}%", settings.handleOpacity, 0.20f..1.0f, glass.textColor) { v ->
                onUpdateSettings { it.copy(handleOpacity = v) }
            }
            TextButton(
                onClick = {
                    onUpdateSettings {
                        it.copy(
                            panelOpacity = 0.88f,
                            panelWidthDp = 104f,
                            panelHeightFraction = 0.68f,
                            panelIconScale = 1.0f,
                            handleHeightFraction = 0.16f,
                            handleOpacity = 0.72f,
                        )
                    }
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(copy.resetDefaults)
            }
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    ink: Color,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valueLabel, color = ink.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

fun localizedShortcutLabel(item: PanelShortcutEntity, copy: AppCopy): String = when (item.itemKey) {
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
