package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SavedClipEntity
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.AppCopy
import com.example.util.MediaUtils
import java.io.File

@Composable
fun GalleryVaultScreen(
    clips: List<SavedClipEntity>,
    copy: AppCopy,
    onClose: () -> Unit,
    onPickPhotoForSmartSelect: () -> Unit,
    onOpenClipInSmartSelect: (Bitmap) -> Unit,
    onTogglePin: (SavedClipEntity) -> Unit,
    onDeleteClip: (SavedClipEntity) -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = statusTop)
            .testTag("gallery_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("gallery_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = copy.cancel)
                }
                Text(copy.gallery, style = MaterialTheme.typography.titleLarge)
            }
            Button(
                onClick = onPickPhotoForSmartSelect,
                modifier = Modifier.padding(end = 8.dp).testTag("gallery_pick_photo_btn"),
            ) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(copy.pickPhoto)
            }
        }

        if (clips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    Icon(
                        Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.45f),
                    )
                    Text(copy.noClips, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = navBottom + 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(clips, key = { it.id }) { clip ->
                    var bmp by remember(clip.filePath) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(clip.filePath) {
                        bmp = MediaUtils.loadBitmapFromFile(clip.filePath, maxSize = 600)
                    }
                    Card(shape = RoundedCornerShape(22.dp)) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(Color(0xFF0E1D33)),
                            ) {
                                bmp?.let { loaded ->
                                    Image(
                                        bitmap = remember(loaded) { loaded.asImageBitmap() },
                                        contentDescription = clip.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (clip.mimeType == "image/gif") {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = Color.Black.copy(alpha = 0.68f),
                                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                                    ) {
                                        Text(
                                            "GIF",
                                            color = CyanGlow,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = clip.title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                IconButton(onClick = { onTogglePin(clip) }) {
                                    Icon(
                                        if (clip.isPinnedOnHome) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = copy.pinToPanel,
                                        tint = if (clip.isPinnedOnHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                IconButton(onClick = { bmp?.let(onOpenClipInSmartSelect) }) {
                                    Icon(Icons.Outlined.CropFree, contentDescription = copy.smartSelect, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = {
                                    val file = File(clip.filePath)
                                    if (file.exists()) {
                                        MediaUtils.shareFile(context, file, clip.mimeType)
                                    }
                                }) {
                                    Icon(Icons.Outlined.Share, contentDescription = copy.share, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { onDeleteClip(clip) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = copy.delete, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
