package com.shzm.data.repository

import com.shzm.data.local.RecognitionHistoryDao
import com.shzm.data.local.RecognitionHistoryEntity
import com.shzm.data.remote.NetworkClient
import com.shzm.data.remote.dto.SyncHistoryItemDto
import com.shzm.data.remote.dto.SyncHistoryRequestDto
import com.shzm.domain.model.HistoryItem
import com.shzm.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

class HistoryRepositoryImpl(
    private val dao: RecognitionHistoryDao,
    private val networkClient: NetworkClient? = null
) : HistoryRepository {

    override fun getHistory(): Flow<List<HistoryItem>> {
        return dao.getAllHistory().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun saveHistory(item: HistoryItem): Long {
        return dao.insert(RecognitionHistoryEntity.fromDomain(item))
    }

    override suspend fun deleteHistoryItem(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun clearHistory() {
        dao.deleteAll()
    }

    override suspend fun syncLocalHistoryToCloud(): Result<Int> {
        val client = networkClient ?: return Result.success(0)
        return try {
            val localItems = dao.getAllHistoryList()
            if (localItems.isEmpty()) {
                return Result.success(0)
            }

            val requestItems = localItems.map { entity ->
                SyncHistoryItemDto(
                    songId = entity.songId,
                    confidence = entity.confidence,
                    recognizedAt = try {
                        Instant.ofEpochMilli(entity.recognizedAt).toString()
                    } catch (_: Exception) {
                        Instant.now().toString()
                    }
                )
            }

            val response = client.getApi().syncHistory(SyncHistoryRequestDto(requestItems))
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.syncedCount)
            } else {
                Result.failure(Exception("Sync failed: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
