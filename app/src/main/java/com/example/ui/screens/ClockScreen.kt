package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.AppCopy
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClockScreen(
    copy: AppCopy,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Stopwatch state
    var swRunning by remember { mutableStateOf(false) }
    var swElapsedMs by remember { mutableLongStateOf(0L) }

    // Timer state
    var timerPresetSec by remember { mutableIntStateOf(60) }
    var timerLeftSec by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LaunchedEffect(swRunning) {
        var last = System.currentTimeMillis()
        while (swRunning) {
            delay(40L)
            val curr = System.currentTimeMillis()
            swElapsedMs += (curr - last)
            last = curr
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerLeftSec > 0) {
            delay(1000L)
            timerLeftSec--
            if (timerLeftSec == 0) timerRunning = false
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop, bottom = navBottom)
            .testTag("clock_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("clock_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
            }
            Text(copy.clock, style = MaterialTheme.typography.titleLarge)
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(copy.clock) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(copy.stopwatch) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(copy.timer) })
        }

        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (selectedTab) {
                0 -> {
                    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.ENGLISH) }
                    val dateFmt = remember { SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH) }
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = timeFmt.format(Date(nowMs)),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = dateFmt.format(Date(nowMs)),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                1 -> {
                    val mins = (swElapsedMs / 60000L)
                    val secs = (swElapsedMs / 1000L) % 60L
                    val tenths = (swElapsedMs / 100L) % 10L
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        Text(
                            text = String.format(Locale.ENGLISH, "%02d:%02d.%d", mins, secs, tenths),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { swRunning = !swRunning },
                                modifier = Modifier.testTag("sw_toggle_btn"),
                            ) { Text(if (swRunning) copy.pause else copy.start) }
                            OutlinedButton(
                                onClick = {
                                    swRunning = false
                                    swElapsedMs = 0L
                                },
                                modifier = Modifier.testTag("sw_reset_btn"),
                            ) { Text(copy.reset) }
                        }
                    }
                }
                2 -> {
                    val mins = timerLeftSec / 60
                    val secs = timerLeftSec % 60
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(
                            text = String.format(Locale.ENGLISH, "%02d:%02d", mins, secs),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30 to "30s", 60 to "1m", 300 to "5m", 600 to "10m").forEach { (sec, label) ->
                                FilterChip(
                                    selected = timerPresetSec == sec,
                                    onClick = {
                                        timerRunning = false
                                        timerPresetSec = sec
                                        timerLeftSec = sec
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    if (timerLeftSec == 0) timerLeftSec = timerPresetSec
                                    timerRunning = !timerRunning
                                },
                                modifier = Modifier.testTag("timer_toggle_btn"),
                            ) { Text(if (timerRunning) copy.pause else copy.start) }
                            OutlinedButton(
                                onClick = {
                                    timerRunning = false
                                    timerLeftSec = timerPresetSec
                                },
                            ) { Text(copy.reset) }
                        }
                    }
                }
            }
        }
    }
}
