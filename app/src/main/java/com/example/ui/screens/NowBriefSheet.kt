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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CalendarEventEntity
import com.example.data.NoteEntity
import com.example.ui.theme.BriefLime
import com.example.ui.theme.BriefTeal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.AppCopy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun NowBriefSheet(
    copy: AppCopy,
    batteryPercent: Int,
    notes: List<NoteEntity>,
    clipsCount: Int,
    events: List<CalendarEventEntity>,
    onClose: () -> Unit,
    onOpenSmartSelect: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    BackHandler { onClose() }

    val cal = remember { Calendar.getInstance() }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 12 -> copy.goodMorning
        hour < 17 -> copy.goodAfternoon
        else -> copy.goodEvening
    }
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(cal.time) }
    val todayLabel = remember { SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH).format(cal.time) }
    val todayEvents = remember(events, todayIso) { events.filter { it.dateIso == todayIso } }
    val pinnedNotes = remember(notes) { notes.filter { it.isPinned }.take(3) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop, bottom = navBottom)
            .testTag("now_brief_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("brief_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
            }
            Text(copy.nowBrief, style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Gradient Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(BriefTeal, Color(0xFF1393C4), BriefLime)),
                        RoundedCornerShape(28.dp),
                    )
                    .padding(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.26f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(copy.offlineBadge, color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                    )
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Text(
                        text = copy.briefTagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }

            // Metrics Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BriefStatCard(
                    icon = Icons.Outlined.BatteryStd,
                    value = "$batteryPercent%",
                    label = "Battery",
                    modifier = Modifier.weight(1f),
                )
                BriefStatCard(
                    icon = Icons.Outlined.Description,
                    value = notes.size.toString(),
                    label = copy.notesCount,
                    modifier = Modifier.weight(1f),
                )
                BriefStatCard(
                    icon = Icons.Outlined.PhotoLibrary,
                    value = clipsCount.toString(),
                    label = copy.clipsCount,
                    modifier = Modifier.weight(1f),
                )
            }

            // Today's Schedule
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("${copy.eventsToday} (${todayEvents.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (todayEvents.isEmpty()) {
                        Text(copy.noEvents, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        todayEvents.forEach { ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(ev.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(ev.timeLabel, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    OutlinedButton(onClick = onOpenCalendar, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.calendar)
                    }
                }
            }

            // Pinned Notes
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.notes, style = MaterialTheme.typography.titleMedium)
                    val shown = if (pinnedNotes.isNotEmpty()) pinnedNotes else notes.take(3)
                    if (shown.isEmpty()) {
                        Text(copy.noNotes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        shown.forEach { note ->
                            Column {
                                Text(note.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium)
                                if (note.content.isNotBlank()) {
                                    Text(
                                        note.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onOpenNotes, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.notes)
                    }
                }
            }

            Button(
                onClick = onOpenSmartSelect,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("brief_smart_select_btn"),
            ) {
                Icon(Icons.Rounded.CropFree, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(copy.smartSelect)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BriefStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(8.dp).size(18.dp),
                )
            }
            Text(value, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
