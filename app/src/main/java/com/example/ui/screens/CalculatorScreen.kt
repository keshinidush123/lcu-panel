package com.example.ui.screens

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.AppCopy
import com.example.util.MediaUtils
import com.example.util.OfflineCalculator
import com.example.util.OfflineUnitConverter
import com.example.util.UnitCategory

@Composable
fun CalculatorScreen(
    copy: AppCopy,
    isGujarati: Boolean,
    hapticEnabled: Boolean,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Calc, 1 = Converter
    var torchOn by remember { mutableStateOf(false) }

    val torchCameraId = remember(context) { findTorchCameraId(context) }

    fun toggleTorch() {
        if (torchCameraId == null) {
            onToast(copy.flashlightUnavailable)
            return
        }
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val next = !torchOn
        runCatching {
            cm.setTorchMode(torchCameraId, next)
            torchOn = next
            onToast(if (next) copy.flashlightOn else copy.flashlightOff)
        }.onFailure {
            onToast(copy.flashlightUnavailable)
        }
    }

    // Keep torch state clean when leaving this screen only if user didn't want surprise off?
    // Actually keep torch independent so it works smoothly like a real tool toggle.
    DisposableEffect(Unit) { onDispose { } }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 6.dp, bottom = navBottom + 12.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("calc_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.backDescCompat)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.calculator,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = copy.offlineBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Live Flashlight Toggle Pill
                Surface(
                    onClick = {
                        if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        toggleTorch()
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = if (torchOn) Color(0xFFFFB020) else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("calc_torch_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = copy.flashlight,
                            tint = if (torchOn) Color(0xFF1F1600) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = copy.flashlight,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (torchOn) Color(0xFF1F1600) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Segmented Tabs
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("calc_tab_calc"),
                ) {
                    Text(copy.calculator)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("calc_tab_converter"),
                ) {
                    Text(copy.unitConverter)
                }
            }

            if (selectedTab == 0) {
                OfflineCalculatorTab(
                    copy = copy,
                    hapticEnabled = hapticEnabled,
                    onCopy = { text ->
                        MediaUtils.copyTextToClipboard(context, text)
                        onToast(copy.copiedResult)
                    },
                )
            } else {
                OfflineUnitConverterTab(
                    copy = copy,
                    isGujarati = isGujarati,
                    onCopy = { text ->
                        MediaUtils.copyTextToClipboard(context, text)
                        onToast(copy.copiedResult)
                    },
                )
            }
        }
    }
}

@Composable
private fun OfflineCalculatorTab(
    copy: AppCopy,
    hapticEnabled: Boolean,
    onCopy: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var expr by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<Pair<String, String>>() }

    val livePreview = remember(expr) {
        if (expr.isBlank()) "0" else OfflineCalculator.evaluate(expr)?.let { OfflineCalculator.format(it) } ?: "…"
    }

    fun appendToken(token: String) {
        if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val ops = setOf("+", "−", "×", "÷")
        if (token in ops && expr.isEmpty()) return
        if (token in ops && expr.last().toString() in ops) {
            expr = expr.dropLast(1) + token
            return
        }
        if (token == ".") {
            val lastPart = expr.split('+', '−', '×', '÷').lastOrNull().orEmpty()
            if (lastPart.contains('.')) return
            if (lastPart.isEmpty()) expr += "0"
        }
        expr += token
    }

    fun pressEquals() {
        val result = OfflineCalculator.evaluate(expr) ?: return
        val formatted = OfflineCalculator.format(result)
        if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        history.add(0, expr to formatted)
        if (history.size > 12) history.removeAt(history.lastIndex)
        expr = formatted
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Display Card
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(28.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = expr.ifBlank { "0" },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 24.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onCopy(livePreview) },
                        modifier = Modifier.testTag("calc_copy_btn"),
                    ) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = copy.copyResult,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = livePreview,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Compact Recent History
        if (history.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(history) { (oldExpr, oldRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { expr = oldRes }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(oldExpr, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        Text("= $oldRes", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Tactile Keypad
        val rows = listOf(
            listOf("C", "%", "⌫", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("00", "0", ".", "="),
        )
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowKeys.forEach { key ->
                        val isOp = key in setOf("÷", "×", "−", "+")
                        val isEq = key == "="
                        val isAction = key in setOf("C", "%", "⌫")
                        val bgBrush = when {
                            isEq -> Brush.linearGradient(listOf(Color(0xFFFF9F0A), Color(0xFFFF6B00)))
                            isOp -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(0.18f), MaterialTheme.colorScheme.primary.copy(0.12f)))
                            isAction -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                            else -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainer))
                        }
                        val ink = when {
                            isEq -> Color.White
                            isOp -> MaterialTheme.colorScheme.primary
                            key == "C" -> Color(0xFFE53935)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                                .background(bgBrush)
                                .border(
                                    1.dp,
                                    if (isEq) Color.Transparent else MaterialTheme.colorScheme.outlineVariant.copy(0.35f),
                                    RoundedCornerShape(22.dp),
                                )
                                .clickable {
                                    when (key) {
                                        "C" -> expr = ""
                                        "⌫" -> if (expr.isNotEmpty()) expr = expr.dropLast(1)
                                        "=" -> pressEquals()
                                        else -> appendToken(key)
                                    }
                                }
                                .testTag("calc_key_$key"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (key == "⌫") {
                                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = copy.delete, tint = ink)
                            } else {
                                Text(
                                    text = key,
                                    fontSize = if (isOp || isEq) 28.sp else 22.sp,
                                    fontWeight = if (isOp || isEq) FontWeight.Bold else FontWeight.SemiBold,
                                    color = ink,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineUnitConverterTab(
    copy: AppCopy,
    isGujarati: Boolean,
    onCopy: (String) -> Unit,
) {
    var category by remember { mutableStateOf(UnitCategory.LENGTH) }
    val units = remember(category) { OfflineUnitConverter.unitsFor(category) }
    var fromCode by remember(category) { mutableStateOf(units.first().code) }
    var toCode by remember(category) { mutableStateOf(units.getOrElse(1) { units.first() }.code) }
    var inputText by remember { mutableStateOf("1") }

    val numericInput = inputText.toDoubleOrNull() ?: 0.0
    val converted = remember(category, numericInput, fromCode, toCode) {
        OfflineUnitConverter.convert(category, numericInput, fromCode, toCode)
    }
    val formattedOutput = remember(converted) { OfflineCalculator.format(converted) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Category chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UnitCategory.entries.forEach { cat ->
                val label = when (cat) {
                    UnitCategory.LENGTH -> copy.unitLength
                    UnitCategory.WEIGHT -> copy.unitWeight
                    UnitCategory.TEMP -> copy.unitTemp
                    UnitCategory.DATA -> copy.unitData
                    UnitCategory.SPEED -> copy.unitSpeed
                }
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(),
                )
            }
        }

        // Input Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { txt ->
                        if (txt.isEmpty() || txt.matches(Regex("^-?\\d*\\.?\\d*$"))) inputText = txt
                    },
                    label = { Text(copy.enterValue) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("conv_input"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    units.forEach { u ->
                        FilterChip(
                            selected = fromCode == u.code,
                            onClick = { fromCode = u.code },
                            label = { Text(if (isGujarati) u.labelGu else u.labelEn) },
                        )
                    }
                }
            }
        }

        // Swap button
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                onClick = {
                    val tmp = fromCode
                    fromCode = toCode
                    toCode = tmp
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp).testTag("conv_swap_btn"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = copy.swapUnits, tint = Color.White)
                }
            }
        }

        // Result Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formattedOutput,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onCopy(formattedOutput) }) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = copy.copyResult,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    units.forEach { u ->
                        FilterChip(
                            selected = toCode == u.code,
                            onClick = { toCode = u.code },
                            label = { Text(if (isGujarati) u.labelGu else u.labelEn) },
                        )
                    }
                }
            }
        }
    }
}

private val AppCopy.backDescCompat: String
    get() = cancel

fun findTorchCameraId(context: Context): String? {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
    return runCatching {
        cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()
}
