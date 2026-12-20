package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.PhraseEntity
import com.example.util.AppCopy
import com.example.util.MediaUtils
import java.util.Locale

@Composable
fun InterpreterScreen(
    phrases: List<PhraseEntity>,
    copy: AppCopy,
    onClose: () -> Unit,
    onAddPhrase: (PhraseEntity) -> Unit,
    onToggleFavorite: (PhraseEntity) -> Unit,
    onDeletePhrase: (PhraseEntity) -> Unit,
    onToast: (String) -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.ENGLISH
            }
        }
        instance
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val filtered = remember(phrases, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) phrases else phrases.filter {
            it.english.lowercase().contains(q) ||
                it.gujarati.lowercase().contains(q) ||
                it.transliteration.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("interpreter_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .padding(bottom = navBottom)
                    .testTag("add_phrase_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = copy.addPhrase)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("interpreter_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(copy.interpreter, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "English ↔ ગુજરાતી • ${copy.offlineBadge}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(copy.search) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("interpreter_search_input"),
            )

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = navBottom + padding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { phrase ->
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        phrase.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onToggleFavorite(phrase) }) {
                                        Icon(
                                            if (phrase.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (phrase.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(onClick = {
                                        tts.language = Locale.ENGLISH
                                        tts.speak(phrase.english, TextToSpeech.QUEUE_FLUSH, null, "p_${phrase.id}")
                                    }) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Speak",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(onClick = {
                                        MediaUtils.copyTextToClipboard(context, "${phrase.english} — ${phrase.gujarati}")
                                        onToast(copy.copiedToClipboard)
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = copy.copiedToClipboard, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = { onDeletePhrase(phrase) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = copy.delete, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                            Text(
                                phrase.english,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                phrase.gujarati,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                            if (phrase.transliteration.isNotBlank()) {
                                Text(
                                    phrase.transliteration,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var eng by remember { mutableStateOf("") }
        var guj by remember { mutableStateOf("") }
        var pron by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAddDialog = false }) {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(copy.addPhrase, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = eng, onValueChange = { eng = it }, label = { Text("English") }, singleLine = true)
                    OutlinedTextField(value = guj, onValueChange = { guj = it }, label = { Text("ગુજરાતી") }, singleLine = true)
                    OutlinedTextField(value = pron, onValueChange = { pron = it }, label = { Text("Pronunciation") }, singleLine = true)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }) { Text(copy.cancel) }
                        Button(
                            onClick = {
                                if (eng.isNotBlank() && guj.isNotBlank()) {
                                    onAddPhrase(
                                        PhraseEntity(
                                            english = eng.trim(),
                                            gujarati = guj.trim(),
                                            transliteration = pron.trim(),
                                            category = "Custom",
                                        )
                                    )
                                    showAddDialog = false
                                }
                            },
                            modifier = Modifier.testTag("save_phrase_btn"),
                        ) { Text(copy.save) }
                    }
                }
            }
        }
    }
}
