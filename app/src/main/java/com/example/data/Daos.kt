package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)
}

@Dao
interface SavedClipDao {
    @Query("SELECT * FROM saved_clips ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedClipEntity>>

    @Query("SELECT * FROM saved_clips WHERE isPinnedOnHome = 1 ORDER BY createdAt DESC")
    fun observePinned(): Flow<List<SavedClipEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(clip: SavedClipEntity): Long

    @Query("UPDATE saved_clips SET isPinnedOnHome = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE saved_clips SET pinOffsetX = :x, pinOffsetY = :y WHERE id = :id")
    suspend fun updatePinOffset(id: Long, x: Float, y: Float)

    @Query("DELETE FROM saved_clips WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PanelShortcutDao {
    @Query("SELECT * FROM panel_shortcuts ORDER BY category DESC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<PanelShortcutEntity>>

    @Query("SELECT * FROM panel_shortcuts WHERE packageName = :pkg LIMIT 1")
    suspend fun findByPackage(pkg: String): PanelShortcutEntity?

    @Query("SELECT * FROM panel_shortcuts WHERE itemKey = :key LIMIT 1")
    suspend fun findByKey(key: String): PanelShortcutEntity?

    @Query("SELECT COUNT(*) FROM panel_shortcuts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PanelShortcutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PanelShortcutEntity>)

    @Update
    suspend fun update(item: PanelShortcutEntity)

    @Delete
    suspend fun delete(item: PanelShortcutEntity)
}

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events ORDER BY dateIso ASC, timeLabel ASC")
    fun observeAll(): Flow<List<CalendarEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: CalendarEventEntity): Long

    @Delete
    suspend fun delete(event: CalendarEventEntity)
}

@Dao
interface PhraseDao {
    @Query("SELECT * FROM phrases ORDER BY isFavorite DESC, category ASC, english ASC")
    fun observeAll(): Flow<List<PhraseEntity>>

    @Query("SELECT COUNT(*) FROM phrases")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(phrase: PhraseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(phrases: List<PhraseEntity>)

    @Query("UPDATE phrases SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)

    @Delete
    suspend fun delete(phrase: PhraseEntity)
}
