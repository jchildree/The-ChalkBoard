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
import com.chalkboard.app.data.inbox.PaperKind
import com.chalkboard.app.data.inbox.PaperStatus
import com.chalkboard.app.data.inbox.RequestDao
import com.chalkboard.app.data.inbox.RequestEntity
import com.chalkboard.app.data.inbox.RequestStatus
import com.chalkboard.app.data.inbox.ocr.OcrLineItem
import com.chalkboard.app.data.inbox.ocr.restockPantry
import com.chalkboard.app.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val paperDao: PaperDao,
    private val requestDao: RequestDao,
    private val syncRepository: SyncRepository,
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

    private val _scanDraft = MutableStateFlow<List<OcrLineItem>?>(null)
    val scanDraft: StateFlow<List<OcrLineItem>?> = _scanDraft.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    fun scanReceipt(imageBytes: ByteArray, mediaType: String) {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            try {
                _scanDraft.value = syncRepository.scanReceipt(imageBytes, mediaType)
            } finally {
                _scanning.value = false
            }
        }
    }

    fun restockFromDraft() {
        val draft = _scanDraft.value ?: return
        val current = uiState.value.pantry
        viewModelScope.launch {
            restockPantry(current, draft, now()) { UUID.randomUUID().toString() }
                .forEach { pantryDao.upsert(it) }
            _scanDraft.value = null
        }
    }

    fun clearScanDraft() {
        _scanDraft.value = null
    }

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

    fun addRequest(text: String, requestedBy: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            requestDao.upsert(
                RequestEntity(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    requestedBy = requestedBy.trim().ifEmpty { "Kid" },
                    status = RequestStatus.PENDING,
                    createdAt = now(),
                )
            )
        }
    }

    fun addPaper(title: String, kind: PaperKind) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            paperDao.upsert(
                PaperEntity(
                    id = UUID.randomUUID().toString(),
                    kind = kind,
                    status = PaperStatus.DRAFT,
                    title = trimmed,
                    capturedAt = now(),
                )
            )
        }
    }

    fun confirmPaper(paper: PaperEntity) {
        viewModelScope.launch {
            paperDao.upsert(paper.copy(status = PaperStatus.CONFIRMED))
        }
    }

    private val inFlightRequests = mutableSetOf<String>()

    fun approveRequest(request: RequestEntity) {
        if (!inFlightRequests.add(request.id)) return
        viewModelScope.launch {
            try {
                syncRepository.create(request.text)
                requestDao.upsert(request.copy(status = RequestStatus.APPROVED))
            } finally {
                inFlightRequests.remove(request.id)
            }
        }
    }

    fun declineRequest(request: RequestEntity) {
        viewModelScope.launch {
            requestDao.upsert(request.copy(status = RequestStatus.DECLINED))
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                val db = app.database
                InboxViewModel(db.pantryDao(), db.paperDao(), db.requestDao(), app.syncRepository)
            }
        }
    }
}
