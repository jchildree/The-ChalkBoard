package com.chalkboard.app.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.inbox.PantryItemEntity
import com.chalkboard.app.data.inbox.PaperDao
import com.chalkboard.app.data.inbox.PaperEntity
import com.chalkboard.app.data.inbox.PaperStatus
import com.chalkboard.app.data.inbox.RequestDao
import com.chalkboard.app.data.inbox.RequestEntity
import com.chalkboard.app.data.inbox.RequestStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class InboxUiState(
    val pantry: List<PantryItemEntity> = emptyList(),
    val drafts: List<PaperEntity> = emptyList(),
    val requests: List<RequestEntity> = emptyList(),
)

class InboxViewModel(
    private val pantryDao: PantryDao,
    paperDao: PaperDao,
    requestDao: RequestDao,
    private val now: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    val uiState: StateFlow<InboxUiState> = combine(
        pantryDao.observeAll(),
        paperDao.observeByStatus(PaperStatus.DRAFT),
        requestDao.observeByStatus(RequestStatus.PENDING),
    ) { pantry, drafts, requests ->
        InboxUiState(pantry = pantry, drafts = drafts, requests = requests)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(),
    )

    fun addPantryItem(name: String, category: String, quantity: Int) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            pantryDao.upsert(
                PantryItemEntity(
                    id = UUID.randomUUID().toString(),
                    name = trimmed,
                    category = category.trim().ifEmpty { "Uncategorized" },
                    quantity = quantity.coerceAtLeast(1),
                    updatedAt = now(),
                )
            )
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                val db = app.database
                InboxViewModel(db.pantryDao(), db.paperDao(), db.requestDao())
            }
        }
    }
}
