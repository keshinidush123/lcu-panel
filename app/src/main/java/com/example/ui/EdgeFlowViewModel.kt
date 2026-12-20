package com.example.ui

import android.app.Application
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CalendarEventEntity
import com.example.data.EdgeFlowRepository
import com.example.data.EdgePanelSettings
import com.example.data.NoteEntity
import com.example.data.PanelShortcutEntity
import com.example.data.PhraseEntity
import com.example.data.SavedClipEntity
import com.example.data.SettingsRepository
import com.example.util.GifEffect
import com.example.util.InstalledAppInfo
import com.example.util.MediaUtils
import com.example.util.OfflineGifEncoder
import com.example.util.copyFor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data object SmartSelect : ActiveOverlay
    data object NowBrief : ActiveOverlay
    data object CreativeStudio : ActiveOverlay
    data object Interpreter : ActiveOverlay
    data object Notes : ActiveOverlay
    data object Gallery : ActiveOverlay
    data object Clock : ActiveOverlay
    data object Calendar : ActiveOverlay
    data object Calculator : ActiveOverlay
    data object AllApps : ActiveOverlay
    data object EditPanel : ActiveOverlay
    data object Settings : ActiveOverlay
}

class EdgeFlowViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repo = EdgeFlowRepository(db)
    val settingsRepo = SettingsRepository(application)

    val settings: StateFlow<EdgePanelSettings> = settingsRepo.settings

    val notes: StateFlow<List<NoteEntity>> = repo.notes.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val savedClips: StateFlow<List<SavedClipEntity>> = repo.savedClips.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val pinnedClips: StateFlow<List<SavedClipEntity>> = repo.pinnedClips.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val panelShortcuts: StateFlow<List<PanelShortcutEntity>> = repo.panelShortcuts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val calendarEvents: StateFlow<List<CalendarEventEntity>> = repo.calendarEvents.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val phrases: StateFlow<List<PhraseEntity>> = repo.phrases.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _isPanelOpen = MutableStateFlow(false)
    val isPanelOpen: StateFlow<Boolean> = _isPanelOpen.asStateFlow()

    private val _activeOverlay = MutableStateFlow<ActiveOverlay>(ActiveOverlay.None)
    val activeOverlay: StateFlow<ActiveOverlay> = _activeOverlay.asStateFlow()

    private val _smartSelectSource = MutableStateFlow<Bitmap?>(null)
    val smartSelectSource: StateFlow<Bitmap?> = _smartSelectSource.asStateFlow()

    private val _studioBackground = MutableStateFlow<Bitmap?>(null)
    val studioBackground: StateFlow<Bitmap?> = _studioBackground.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _batteryPercent = MutableStateFlow(MediaUtils.readBatteryPercent(application))
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _customBackdropBitmap = MutableStateFlow<Bitmap?>(null)
    val customBackdropBitmap: StateFlow<Bitmap?> = _customBackdropBitmap.asStateFlow()

    private val _gifPreviewBytes = MutableStateFlow<ByteArray?>(null)
    val gifPreviewBytes: StateFlow<ByteArray?> = _gifPreviewBytes.asStateFlow()

    init {
        viewModelScope.launch {
            repo.seedDefaultsIfEmpty()
            refreshInstalledApps()
            settings.value.customBackdropPath?.let { path ->
                _customBackdropBitmap.value = MediaUtils.loadBitmapFromFile(path, maxSize = 1440)
            }
        }
    }

    private fun copy() = copyFor(settings.value.languageCode)

    fun refreshBattery() {
        _batteryPercent.value = MediaUtils.readBatteryPercent(getApplication())
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = MediaUtils.loadLaunchableApps(getApplication())
        }
    }

    fun openPanel() {
        _isPanelOpen.value = true
    }

    fun closePanel() {
        _isPanelOpen.value = false
    }

    fun setPanelOpen(open: Boolean) {
        _isPanelOpen.value = open
    }

    fun openOverlay(overlay: ActiveOverlay, keepPanel: Boolean = false) {
        if (!keepPanel && settings.value.autoCloseOnLaunch) {
            _isPanelOpen.value = false
        }
        if (overlay == ActiveOverlay.NowBrief) refreshBattery()
        _activeOverlay.value = overlay
    }

    fun closeOverlay() {
        _activeOverlay.value = ActiveOverlay.None
    }

    fun openSmartSelectWithBitmap(bitmap: Bitmap) {
        _smartSelectSource.value = bitmap
        _isPanelOpen.value = false
        _activeOverlay.value = ActiveOverlay.SmartSelect
    }

    fun openSmartSelectFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = MediaUtils.loadBitmapFromUri(getApplication(), uri, maxSize = 1440)
            if (bmp != null) {
                openSmartSelectWithBitmap(bmp)
            }
        }
    }

    fun openStudioWithBackground(bitmap: Bitmap?) {
        _studioBackground.value = bitmap
        _isPanelOpen.value = false
        _activeOverlay.value = ActiveOverlay.CreativeStudio
    }

    fun launchShortcut(shortcut: PanelShortcutEntity) {
        when (shortcut.itemKey) {
            EdgeFlowRepository.KEY_SMART_SELECT -> openOverlay(ActiveOverlay.SmartSelect)
            EdgeFlowRepository.KEY_NOW_BRIEF -> openOverlay(ActiveOverlay.NowBrief)
            EdgeFlowRepository.KEY_CREATIVE_STUDIO -> openStudioWithBackground(null)
            EdgeFlowRepository.KEY_INTERPRETER -> openOverlay(ActiveOverlay.Interpreter)
            EdgeFlowRepository.KEY_NOTES -> openOverlay(ActiveOverlay.Notes)
            EdgeFlowRepository.KEY_GALLERY -> openOverlay(ActiveOverlay.Gallery)
            EdgeFlowRepository.KEY_CLOCK -> openOverlay(ActiveOverlay.Clock)
            EdgeFlowRepository.KEY_CALENDAR -> openOverlay(ActiveOverlay.Calendar)
            EdgeFlowRepository.KEY_CALCULATOR -> openOverlay(ActiveOverlay.Calculator)
            else -> shortcut.packageName?.let { pkg -> launchDeviceApp(pkg) }
        }
    }

    fun launchDeviceApp(packageName: String) {
        if (settings.value.autoCloseOnLaunch) _isPanelOpen.value = false
        val ok = MediaUtils.launchApp(getApplication(), packageName)
        if (!ok) {
            emitToast("Could not launch app")
        }
    }

    fun toggleAppInPanel(app: InstalledAppInfo) {
        viewModelScope.launch {
            val count = panelShortcuts.value.count { it.category == "APP" }
            val added = repo.addOrToggleAppShortcut(app.packageName, app.label, count)
            emitToast(if (added) "${app.label} • ${copy().pinnedInPanel}" else "${app.label} removed")
        }
    }

    fun toggleShortcutEnabled(item: PanelShortcutEntity) {
        viewModelScope.launch { repo.toggleShortcut(item) }
    }

    fun moveShortcut(list: List<PanelShortcutEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        viewModelScope.launch {
            val a = list[fromIndex]
            val b = list[toIndex]
            if (a.sortOrder == b.sortOrder) {
                repo.swapShortcutOrder(a.copy(sortOrder = fromIndex), b.copy(sortOrder = toIndex))
            } else {
                repo.swapShortcutOrder(a, b)
            }
        }
    }

    fun deleteAppShortcut(item: PanelShortcutEntity) {
        viewModelScope.launch { repo.deleteShortcut(item) }
    }

    // Notes
    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { repo.saveNote(note) }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { repo.deleteNote(note) }
    }

    // Calendar Events
    fun saveEvent(event: CalendarEventEntity) {
        viewModelScope.launch { repo.saveEvent(event) }
    }

    fun deleteEvent(event: CalendarEventEntity) {
        viewModelScope.launch { repo.deleteEvent(event) }
    }

    // Offline Phrases
    fun savePhrase(phrase: PhraseEntity) {
        viewModelScope.launch { repo.savePhrase(phrase) }
    }

    fun togglePhraseFavorite(phrase: PhraseEntity) {
        viewModelScope.launch { repo.togglePhraseFavorite(phrase.id, !phrase.isFavorite) }
    }

    fun deletePhrase(phrase: PhraseEntity) {
        viewModelScope.launch { repo.deletePhrase(phrase) }
    }

    // Clips & Smart Select Actions
    fun saveBitmapClip(bitmap: Bitmap, title: String = "Smart select", pinOnHome: Boolean = false, exportToGallery: Boolean = true) {
        viewModelScope.launch {
            _isBusy.value = true
            val opaque = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                MediaUtils.ensureOpaqueSoftwareBitmap(bitmap)
            }
            val internal = MediaUtils.saveBitmapInternal(getApplication(), opaque, prefix = "clip")
            repo.insertClip(
                SavedClipEntity(
                    title = title,
                    filePath = internal.absolutePath,
                    mimeType = "image/png",
                    width = opaque.width,
                    height = opaque.height,
                    isPinnedOnHome = pinOnHome,
                    pinOffsetX = 0.08f,
                    pinOffsetY = 0.24f,
                )
            )
            val savedOk = if (exportToGallery) {
                MediaUtils.saveBitmapToGallery(getApplication(), opaque)
            } else true
            _isBusy.value = false
            emitToast(
                when {
                    pinOnHome -> copy().pinnedToScreen
                    savedOk -> copy().savedToGallery
                    else -> copy().saveFailed
                }
            )
            if (pinOnHome) {
                _activeOverlay.value = ActiveOverlay.None
            }
        }
    }

    fun copyBitmapToClipboard(bitmap: Bitmap) {
        viewModelScope.launch {
            val opaque = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                MediaUtils.ensureOpaqueSoftwareBitmap(bitmap)
            }
            val file = MediaUtils.saveBitmapInternal(getApplication(), opaque, prefix = "copy")
            val ok = MediaUtils.copyImageToClipboard(getApplication(), file)
            emitToast(if (ok) copy().copiedToClipboard else copy().copyFailed)
        }
    }

    fun shareBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val opaque = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                MediaUtils.ensureOpaqueSoftwareBitmap(bitmap)
            }
            val file = MediaUtils.saveBitmapInternal(getApplication(), opaque, prefix = "share")
            MediaUtils.shareFile(getApplication(), file, "image/png")
        }
    }

    fun createGifFromBitmap(bitmap: Bitmap, effect: GifEffect, saveNow: Boolean = true) {
        viewModelScope.launch {
            _isBusy.value = true
            val opaque = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                MediaUtils.ensureOpaqueSoftwareBitmap(bitmap)
            }
            val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                OfflineGifEncoder.generateAnimatedGif(opaque, effect)
            }
            _gifPreviewBytes.value = bytes
            if (saveNow) {
                val file = MediaUtils.saveBytesInternal(getApplication(), bytes, "gif", prefix = "gif")
                repo.insertClip(
                    SavedClipEntity(
                        title = "GIF • ${effect.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        filePath = file.absolutePath,
                        mimeType = "image/gif",
                        width = opaque.width,
                        height = opaque.height,
                    )
                )
                val ok = MediaUtils.saveGifToGallery(getApplication(), bytes)
                emitToast(if (ok) copy().savedToGallery else copy().saveFailed)
            }
            _isBusy.value = false
        }
    }

    fun shareGifBytes(bytes: ByteArray) {
        viewModelScope.launch {
            val file = MediaUtils.saveBytesInternal(getApplication(), bytes, "gif", prefix = "share_gif")
            MediaUtils.shareFile(getApplication(), file, "image/gif")
        }
    }

    fun clearGifPreview() {
        _gifPreviewBytes.value = null
    }

    fun setWallpaperFromBitmap(bitmap: Bitmap, target: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val opaque = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                MediaUtils.ensureOpaqueSoftwareBitmap(bitmap)
            }
            if (target == -1) {
                // Set as EdgeFlow workspace canvas backdrop
                val file = MediaUtils.saveBitmapInternal(getApplication(), opaque, prefix = "canvas")
                _customBackdropBitmap.value = opaque
                settingsRepo.update { it.copy(backdropId = "custom", customBackdropPath = file.absolutePath) }
                emitToast(copy().wallpaperSetSuccess)
            } else {
                val ok = MediaUtils.setDeviceWallpaper(getApplication(), opaque, target)
                emitToast(if (ok) copy().wallpaperSetSuccess else copy().saveFailed)
            }
            _isBusy.value = false
        }
    }

    fun setCustomBackdropFromUri(uri: Uri) {
        viewModelScope.launch {
            val file = MediaUtils.copyUriToInternal(getApplication(), uri, prefix = "backdrop") ?: return@launch
            val bmp = MediaUtils.loadBitmapFromFile(file.absolutePath, maxSize = 1440)
            if (bmp != null) {
                _customBackdropBitmap.value = bmp
                settingsRepo.update { it.copy(backdropId = "custom", customBackdropPath = file.absolutePath) }
                emitToast(copy().wallpaperSetSuccess)
            }
        }
    }

    fun toggleClipPinned(id: Long, pinned: Boolean) {
        viewModelScope.launch {
            repo.setClipPinned(id, pinned)
            emitToast(if (pinned) copy().pinnedToScreen else copy().unpinned)
        }
    }

    fun updateClipPinOffset(id: Long, x: Float, y: Float) {
        viewModelScope.launch {
            repo.updateClipPinOffset(id, x.coerceIn(0f, 0.72f), y.coerceIn(0.06f, 0.78f))
        }
    }

    fun deleteClip(clip: SavedClipEntity) {
        viewModelScope.launch {
            runCatching { java.io.File(clip.filePath).delete() }
            repo.deleteClip(clip.id)
        }
    }

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    fun updateSettings(transform: (EdgePanelSettings) -> EdgePanelSettings) {
        settingsRepo.update(transform)
    }

    fun applyWallpaperTargetName(flag: Int): String = when (flag) {
        WallpaperManager.FLAG_SYSTEM -> copy().wallpaperHome
        WallpaperManager.FLAG_LOCK -> copy().wallpaperLock
        else -> copy().wallpaperBoth
    }
}
