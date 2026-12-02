package org.greensidegaming.chalkboard.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.auth.AuthRepository
import org.greensidegaming.chalkboard.data.inbox.ocr.ScanLimitException
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.inbox.PaperDao
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.PaperStatus
import org.greensidegaming.chalkboard.data.inbox.RequestDao
import org.greensidegaming.chalkboard.data.inbox.RequestEntity
import org.greensidegaming.chalkboard.data.inbox.RequestStatus
import org.greensidegaming.chalkboard.data.inbox.ocr.OcrLineItem
import org.greensidegaming.chalkboard.data.inbox.ocr.restockPantry
import org.greensidegaming.chalkboard.data.pricing.PricingRepository
import org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import org.greensidegaming.chalkboard.ui.projects.ProjectsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class InboxUiState(
    val pantry: List<PantryItemEntity> = emptyList(),
    val drafts: List<PaperEntity> = emptyList(),
    val requests: List<RequestEntity> = emptyList(),
    val projectNames: List<String> = emptyList(),
)

class InboxViewModel(
    private val pantryDao: PantryDao,
    private val paperDao: PaperDao,
    private val requestDao: RequestDao,
    private val syncRepository: SyncRepository,
    private val shoppingListRepository: ShoppingListRepository,
    private val pricingRepository: PricingRepository,
    private val authRepository: AuthRepository,
    private val now: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _priceLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val priceLabels: StateFlow<Map<String, String>> = _priceLabels.asStateFlow()

    // Unknown role hides Approve/Decline; the server also rejects kid decisions.
    val canDecide: StateFlow<Boolean> = authRepository.role
        .map { it == "adult" || it == "admin" }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch { _priceLabels.value = pricingRepository.typical() }
        viewModelScope.launch { authRepository.refreshRole() }
    }

    val uiState: StateFlow<InboxUiState> = combine(
        pantryDao.observeAll(),
        paperDao.observeByStatus(PaperStatus.DRAFT),
        requestDao.observeByStatus(RequestStatus.PENDING),
        syncRepository.projects,
    ) { pantry, drafts, requests, projects ->
        InboxUiState(
            pantry = pantry,
            drafts = drafts,
            requests = requests,
            projectNames = projects.filter { it.status != ProjectsViewModel.STATUS_ARCHIVED }.map { it.name },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(),
    )

    private val _scanDraft = MutableStateFlow<List<OcrLineItem>?>(null)
    val scanDraft: StateFlow<List<OcrLineItem>?> = _scanDraft.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _scanError = MutableStateFlow(false)
    val scanError: StateFlow<Boolean> = _scanError.asStateFlow()

    private val _scanLimitMessage = MutableStateFlow<String?>(null)
    val scanLimitMessage: StateFlow<String?> = _scanLimitMessage.asStateFlow()

    fun clearScanLimit() {
        _scanLimitMessage.value = null
    }

    fun scanReceipt(imageBytes: ByteArray, mediaType: String) {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            _scanError.value = false
            _scanLimitMessage.value = null
            try {
                val result = syncRepository.scanReceipt(imageBytes, mediaType)
                if (result == null) {
                    _scanError.value = true
                } else {
                    _scanDraft.value = result
                }
            } catch (e: ScanLimitException) {
                _scanLimitMessage.value = e.userMessage
            } finally {
                _scanning.value = false
            }
        }
    }

    fun restockFromDraft() {
        val draft = _scanDraft.value ?: return
        val current = uiState.value.pantry
        viewModelScope.launch {
            val ts = now()
            restockPantry(current, draft, ts) { UUID.randomUUID().toString() }
                .forEach { pantryDao.upsert(it) }
            // ponytail: receipts carry no store name yet; record with empty store
            // ("usually $X"). Add store once OCR or the confirm screen captures it.
            pricingRepository.recordFromReceipt(draft, store = "", now = ts)
            _priceLabels.value = pricingRepository.typical()
            _scanDraft.value = null
        }
    }

    fun clearScanDraft() {
        _scanDraft.value = null
    }

    fun clearScanError() {
        _scanError.value = false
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
            syncRepository.createRequest(trimmed, requestedBy.trim().ifEmpty { "Kid" })
        }
    }

    fun confirmPaper(paper: PaperEntity) {
        viewModelScope.launch {
            syncRepository.confirmDocument(paper.id)
        }
    }

    private val inFlightRequests = mutableSetOf<String>()

    fun approveRequest(request: RequestEntity) {
        if (!inFlightRequests.add(request.id)) return
        viewModelScope.launch {
            try {
                shoppingListRepository.addOrMerge(request.text, "")
                syncRepository.setRequestStatus(request.id, RequestStatus.APPROVED)
            } finally {
                inFlightRequests.remove(request.id)
            }
        }
    }

    fun declineRequest(request: RequestEntity) {
        viewModelScope.launch {
            syncRepository.setRequestStatus(request.id, RequestStatus.DECLINED)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                val db = app.database
                InboxViewModel(db.pantryDao(), db.paperDao(), db.requestDao(), app.syncRepository, app.shoppingListRepository, app.pricingRepository, app.authRepository)
            }
        }
    }
}
