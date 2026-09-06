package com.shzm.domain.usecase

import com.shzm.domain.model.HistoryItem
import com.shzm.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow

class GetHistoryUseCase(
    private val historyRepository: HistoryRepository
) {
    operator fun invoke(): Flow<List<HistoryItem>> = historyRepository.getHistory()
}

class DeleteHistoryUseCase(
    private val historyRepository: HistoryRepository
) {
    suspend operator fun invoke(id: Long) = historyRepository.deleteHistoryItem(id)
}

class ClearHistoryUseCase(
    private val historyRepository: HistoryRepository
) {
    suspend operator fun invoke() = historyRepository.clearHistory()
}

class SyncHistoryUseCase(
    private val historyRepository: HistoryRepository
) {
    suspend operator fun invoke(): Result<Int> = historyRepository.syncLocalHistoryToCloud()
}
