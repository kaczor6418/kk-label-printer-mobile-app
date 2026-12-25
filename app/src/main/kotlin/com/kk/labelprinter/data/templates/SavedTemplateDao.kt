package com.kk.labelprinter.data.templates

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data Access Object for frozen label templates stored in Room. */
@Dao
interface SavedTemplateDao {
    /** Inserts or replaces a frozen [SavedTemplateEntity]. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedTemplateEntity)

    /** Streams all templates ordered from newest to oldest. */
    @Query("SELECT * FROM saved_templates ORDER BY created_at DESC")
    fun observeAll(): Flow<List<SavedTemplateEntity>>

    /** Loads a single template by [id], or `null` if absent. */
    @Query("SELECT * FROM saved_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedTemplateEntity?

    /** Deletes a single template record by [id]. */
    @Query("DELETE FROM saved_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}
