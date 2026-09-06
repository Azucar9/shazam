package com.shzm.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shzm.domain.model.HistoryItem
import com.shzm.domain.usecase.ClearHistoryUseCase
import com.shzm.domain.usecase.DeleteHistoryUseCase
import com.shzm.domain.usecase.GetHistoryUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    getHistoryUseCase: GetHistoryUseCase,
    private val deleteHistoryUseCase: DeleteHistoryUseCase,
    private val clearHistoryUseCase: ClearHistoryUseCase
) : ViewModel() {

    val historyItems: StateFlow<List<HistoryItem>> = getHistoryUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            deleteHistoryUseCase(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            clearHistoryUseCase()
        }
    }
}
