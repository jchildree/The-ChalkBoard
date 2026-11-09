package com.chalkboard.app.ui.pantry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.inbox.PantryItemEntity
import com.chalkboard.app.data.pricing.PricingRepository
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PantryViewModel(
    private val pantryDao: PantryDao,
    private val pricingRepository: PricingRepository,
) : ViewModel() {

    val items: StateFlow<List<PantryItemEntity>> = pantryDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _priceLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val priceLabels: StateFlow<Map<String, String>> = _priceLabels.asStateFlow()

    init {
        viewModelScope.launch { _priceLabels.value = pricingRepository.typical() }
    }

    fun add(name: String, category: String, quantity: Int) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            pantryDao.upsert(
                PantryItemEntity(
                    id = UUID.randomUUID().toString(),
                    name = trimmed,
                    category = category.trim().ifEmpty { "Uncategorized" },
                    quantity = quantity.coerceAtLeast(1),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    // Zero or less removes the item.
    fun setQuantity(item: PantryItemEntity, quantity: Int) {
        viewModelScope.launch {
            if (quantity <= 0) {
                pantryDao.delete(item.id)
            } else {
                pantryDao.upsert(item.copy(quantity = quantity, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                PantryViewModel(app.database.pantryDao(), app.pricingRepository)
            }
        }
    }
}
