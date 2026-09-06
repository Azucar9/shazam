package com.shzm.domain.repository

import com.shzm.domain.model.HistoryItem
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun getHistory(): Flow<List<HistoryItem>>
    suspend fun saveHistory(item: HistoryItem): Long
    suspend fun deleteHistoryItem(id: Long)
    suspend fun clearHistory()
    suspend fun syncLocalHistoryToCloud(): Result<Int>
}
