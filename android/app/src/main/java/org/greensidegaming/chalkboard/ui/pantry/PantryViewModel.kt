package org.greensidegaming.chalkboard.ui.pantry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.pricing.PricingRepository
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Staple(val name: String, val category: String, val quantity: Int = 1)

// Specific names ("Black pepper") so the substring matcher does not count them as bell peppers.
val StarterStaples: List<Staple> = listOf(
    "Produce" to listOf("Onions", "Garlic", "Potatoes", "Lemons", "Apples", "Bananas", "Oranges"),
    "Dairy" to listOf("Milk", "Butter", "Eggs", "Cheddar cheese"),
    "Bakery" to listOf("Bread"),
    "Pantry" to listOf(
        "Flour", "Sugar", "Brown sugar", "Rice", "Pasta", "Oats", "Olive oil",
        "Vegetable oil", "Canned tomatoes", "Chicken broth", "Beef broth", "Baking powder", "Baking soda", "Honey",
    ),
    "Spices" to listOf("Salt", "Black pepper", "Cinnamon", "Chili powder", "Garlic powder",
        "Italian seasoning", "Oregano", "Parsley"),
    "Condiments" to listOf("Ketchup", "Mustard", "Mayonnaise", "Soy sauce", "Vinegar", "BBQ sauce"),
).flatMap { (category, names) ->
    // Recipes count eggs without a unit, so one would not cover "2 eggs".
    names.map { Staple(it, category, if (it == "Eggs") 12 else 1) }
}

// Exact name only: "peanut butter" must not hide "Butter".
fun missingStaples(owned: List<String>): List<Staple> {
    val have = owned.map { it.trim().lowercase() }.toSet()
    return StarterStaples.filter { it.name.lowercase() !in have }
}

/** The pantry line with this name, ignoring case and spaces around it. */
fun findPantryItem(items: List<PantryItemEntity>, name: String): PantryItemEntity? =
    items.firstOrNull { name.trim().isNotEmpty() && it.name.trim().equals(name.trim(), ignoreCase = true) }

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
            val amount = quantity.coerceAtLeast(1)
            val now = System.currentTimeMillis()
            // The same item again raises its amount instead of adding a second line.
            val existing = findPantryItem(pantryDao.observeAll().first(), trimmed)
            pantryDao.upsert(
                existing?.copy(quantity = existing.quantity + amount, updatedAt = now)
                    ?: PantryItemEntity(
                        id = UUID.randomUUID().toString(),
                        name = trimmed,
                        category = category.trim().ifEmpty { "Uncategorized" },
                        quantity = amount,
                        updatedAt = now,
                    ),
            )
            org.greensidegaming.chalkboard.ads.Ads.afterUserAdd()
        }
    }

    fun addStaples(staples: List<Staple>) = staples.forEach { add(it.name, it.category, it.quantity) }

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
