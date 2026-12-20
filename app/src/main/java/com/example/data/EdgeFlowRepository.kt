package com.example.data

import kotlinx.coroutines.flow.Flow

class EdgeFlowRepository(private val db: AppDatabase) {
    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()
    val savedClips: Flow<List<SavedClipEntity>> = db.savedClipDao().observeAll()
    val pinnedClips: Flow<List<SavedClipEntity>> = db.savedClipDao().observePinned()
    val panelShortcuts: Flow<List<PanelShortcutEntity>> = db.panelShortcutDao().observeAll()
    val calendarEvents: Flow<List<CalendarEventEntity>> = db.calendarEventDao().observeAll()
    val phrases: Flow<List<PhraseEntity>> = db.phraseDao().observeAll()

    suspend fun seedDefaultsIfEmpty() {
        if (db.panelShortcutDao().count() == 0) {
            db.panelShortcutDao().insertAll(defaultPanelShortcuts())
        } else if (db.panelShortcutDao().findByKey(KEY_CALCULATOR) == null) {
            db.panelShortcutDao().insert(
                PanelShortcutEntity(
                    itemKey = KEY_CALCULATOR,
                    label = "Calculator",
                    category = "BUILTIN",
                    isEnabled = true,
                    sortOrder = 4,
                )
            )
        }
        if (db.phraseDao().count() == 0) {
            db.phraseDao().insertAll(defaultOfflinePhrases())
        }
    }

    suspend fun saveNote(note: NoteEntity) {
        if (note.id == 0L) {
            db.noteDao().insert(note)
        } else {
            db.noteDao().update(note.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteNote(note: NoteEntity) = db.noteDao().delete(note)

    suspend fun insertClip(clip: SavedClipEntity): Long = db.savedClipDao().insert(clip)

    suspend fun setClipPinned(id: Long, pinned: Boolean) = db.savedClipDao().setPinned(id, pinned)

    suspend fun updateClipPinOffset(id: Long, x: Float, y: Float) =
        db.savedClipDao().updatePinOffset(id, x, y)

    suspend fun deleteClip(id: Long) = db.savedClipDao().deleteById(id)

    suspend fun toggleShortcut(item: PanelShortcutEntity) {
        db.panelShortcutDao().update(item.copy(isEnabled = !item.isEnabled))
    }

    suspend fun swapShortcutOrder(a: PanelShortcutEntity, b: PanelShortcutEntity) {
        db.panelShortcutDao().update(a.copy(sortOrder = b.sortOrder))
        db.panelShortcutDao().update(b.copy(sortOrder = a.sortOrder))
    }

    suspend fun addOrToggleAppShortcut(packageName: String, label: String, currentCount: Int): Boolean {
        val existing = db.panelShortcutDao().findByPackage(packageName)
        return if (existing != null) {
            db.panelShortcutDao().delete(existing)
            false
        } else {
            db.panelShortcutDao().insert(
                PanelShortcutEntity(
                    itemKey = "app_$packageName",
                    label = label,
                    category = "APP",
                    packageName = packageName,
                    isEnabled = true,
                    sortOrder = currentCount + 10,
                )
            )
            true
        }
    }

    suspend fun deleteShortcut(item: PanelShortcutEntity) = db.panelShortcutDao().delete(item)

    suspend fun saveEvent(event: CalendarEventEntity) = db.calendarEventDao().insert(event)

    suspend fun deleteEvent(event: CalendarEventEntity) = db.calendarEventDao().delete(event)

    suspend fun savePhrase(phrase: PhraseEntity) = db.phraseDao().insert(phrase)

    suspend fun togglePhraseFavorite(id: Long, favorite: Boolean) =
        db.phraseDao().setFavorite(id, favorite)

    suspend fun deletePhrase(phrase: PhraseEntity) = db.phraseDao().delete(phrase)

    companion object {
        const val KEY_SMART_SELECT = "tool_smart_select"
        const val KEY_NOW_BRIEF = "tool_now_brief"
        const val KEY_CREATIVE_STUDIO = "tool_creative_studio"
        const val KEY_INTERPRETER = "tool_interpreter"
        const val KEY_NOTES = "builtin_notes"
        const val KEY_GALLERY = "builtin_gallery"
        const val KEY_CLOCK = "builtin_clock"
        const val KEY_CALENDAR = "builtin_calendar"
        const val KEY_CALCULATOR = "builtin_calculator"

        private fun defaultPanelShortcuts() = listOf(
            PanelShortcutEntity(itemKey = KEY_SMART_SELECT, label = "Smart select", category = "TOOL", isEnabled = true, sortOrder = 0),
            PanelShortcutEntity(itemKey = KEY_NOW_BRIEF, label = "Now brief", category = "TOOL", isEnabled = true, sortOrder = 1),
            PanelShortcutEntity(itemKey = KEY_CREATIVE_STUDIO, label = "Creative studio", category = "TOOL", isEnabled = true, sortOrder = 2),
            PanelShortcutEntity(itemKey = KEY_INTERPRETER, label = "Interpreter", category = "TOOL", isEnabled = true, sortOrder = 3),
            PanelShortcutEntity(itemKey = KEY_NOTES, label = "Notes", category = "BUILTIN", isEnabled = true, sortOrder = 0),
            PanelShortcutEntity(itemKey = KEY_GALLERY, label = "Gallery", category = "BUILTIN", isEnabled = true, sortOrder = 1),
            PanelShortcutEntity(itemKey = KEY_CLOCK, label = "Clock", category = "BUILTIN", isEnabled = true, sortOrder = 2),
            PanelShortcutEntity(itemKey = KEY_CALENDAR, label = "Calendar", category = "BUILTIN", isEnabled = true, sortOrder = 3),
            PanelShortcutEntity(itemKey = KEY_CALCULATOR, label = "Calculator", category = "BUILTIN", isEnabled = true, sortOrder = 4),
        )

        private fun defaultOfflinePhrases() = listOf(
            PhraseEntity(english = "Hello, how are you?", gujarati = "નમસ્તે, તમે કેમ છો?", transliteration = "Namaste, tame kem cho?", category = "Greetings"),
            PhraseEntity(english = "Good morning", gujarati = "સુપ્રભાત", transliteration = "Suprabhat", category = "Greetings"),
            PhraseEntity(english = "Good night", gujarati = "શુભ રાત્રી", transliteration = "Shubh ratri", category = "Greetings"),
            PhraseEntity(english = "Thank you very much", gujarati = "ખૂબ ખૂબ આભાર", transliteration = "Khub khub aabhar", category = "Everyday"),
            PhraseEntity(english = "Please help me", gujarati = "કૃપા કરીને મારી મદદ કરો", transliteration = "Krupa karine mari madad karo", category = "Everyday"),
            PhraseEntity(english = "Excuse me", gujarati = "માફ કરજો", transliteration = "Maaf karjo", category = "Everyday"),
            PhraseEntity(english = "I am fine", gujarati = "હું મજામાં છું", transliteration = "Hu majama chu", category = "Greetings"),
            PhraseEntity(english = "Where is this place?", gujarati = "આ જગ્યા ક્યાં છે?", transliteration = "Aa jagya kya chhe?", category = "Travel"),
            PhraseEntity(english = "How much does it cost?", gujarati = "આની કિંમત કેટલી છે?", transliteration = "Aani kimat ketli chhe?", category = "Travel"),
            PhraseEntity(english = "Call me later", gujarati = "મને પછી ફોન કરજો", transliteration = "Mane pachhi phone karjo", category = "Work"),
            PhraseEntity(english = "Let's meet tomorrow", gujarati = "ચાલો કાલે મળીએ", transliteration = "Chalo kaale maliye", category = "Work"),
            PhraseEntity(english = "Everything is ready", gujarati = "બધું તૈયાર છે", transliteration = "Badhu taiyar chhe", category = "Work"),
            PhraseEntity(english = "Save this note", gujarati = "આ નોંધ સાચવી લો", transliteration = "Aa nondh saachvi lo", category = "Quick"),
            PhraseEntity(english = "Open settings", gujarati = "સેટિંગ્સ ખોલો", transliteration = "Settings kholo", category = "Quick"),
            PhraseEntity(english = "Take a break", gujarati = "થોડો આરામ કરો", transliteration = "Thodo aaram karo", category = "Everyday"),
            PhraseEntity(english = "Water, please", gujarati = "કૃપા કરીને પાણી આપો", transliteration = "Krupa karine paani aapo", category = "Travel"),
            PhraseEntity(english = "See you soon", gujarati = "જલ્દી મળીશું", transliteration = "Jaldi malishu", category = "Greetings"),
            PhraseEntity(english = "What time is it?", gujarati = "અત્યારે કેટલા વાગ્યા છે?", transliteration = "Atyare ketla vaagya chhe?", category = "Everyday"),
        )
    }
}
