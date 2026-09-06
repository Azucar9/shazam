package com.shzm.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecognitionHistoryDao {

    @Query("SELECT * FROM recognition_history ORDER BY recognizedAt DESC")
    fun getAllHistory(): Flow<List<RecognitionHistoryEntity>>

    @Query("SELECT * FROM recognition_history ORDER BY recognizedAt DESC")
    suspend fun getAllHistoryList(): List<RecognitionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecognitionHistoryEntity): Long

    @Query("DELETE FROM recognition_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recognition_history")
    suspend fun deleteAll()
}
