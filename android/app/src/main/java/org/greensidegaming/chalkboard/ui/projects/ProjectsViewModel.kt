package org.greensidegaming.chalkboard.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.projects.Project
import org.greensidegaming.chalkboard.data.projects.ProjectStep
import org.greensidegaming.chalkboard.data.projects.ProjectSupplyItem
import org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProjectsUiState(
    val projects: List<Project> = emptyList(),
    val project: Project? = null,
    val steps: List<ProjectStep> = emptyList(),
    val supplies: List<ProjectSupplyItem> = emptyList(),
    val showArchived: Boolean = false,
    val archivedCount: Int = 0,
) {
    val doneSteps: Int get() = steps.count { it.done }
    val totalSteps: Int get() = steps.size
    val progress: Float get() = if (totalSteps == 0) 0f else doneSteps.toFloat() / totalSteps
}

class ProjectsViewModel(
    private val syncRepository: SyncRepository,
    private val shoppingListRepository: ShoppingListRepository,
) : ViewModel() {

    private val selectedId = MutableStateFlow<String?>(null)
    private val showArchived = MutableStateFlow(false)

    val uiState: StateFlow<ProjectsUiState> = combine(
        syncRepository.projects,
        syncRepository.projectSteps,
        syncRepository.projectSupplyItems,
        selectedId,
        showArchived,
    ) { all, steps, supplies, selId, archived ->
        val projects = all.filter { (it.status == STATUS_ARCHIVED) == archived }
        val project = projects.firstOrNull { it.id == selId } ?: projects.firstOrNull()
        ProjectsUiState(
            projects = projects,
            showArchived = archived,
            archivedCount = all.count { it.status == STATUS_ARCHIVED },
            project = project,
            steps = if (project == null) emptyList() else steps.filter { it.projectId == project.id },
            supplies = if (project == null) emptyList() else supplies.filter { it.projectId == project.id },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectsUiState(),
    )

    init {
        viewModelScope.launch {
            syncRepository.projectSupplyItems.first().forEach { supply ->
                val legacy = supply.groceryItemId?.let { syncRepository.legacyGroceryItem(it) } ?: return@forEach
                if (legacy.deleted || legacy.checked) return@forEach
                val newId = shoppingListRepository.addOrMerge(supply.name, supply.quantity.toString()) ?: return@forEach
                syncRepository.updateProjectSupplyItem(supply.copy(groceryItemId = newId))
            }
        }
        viewModelScope.launch {
            if (syncRepository.projects.first().isNotEmpty()) return@launch
            val projectId = syncRepository.createProject(
                name = "Backyard remodel",
                budgetSpentCents = 240_000,
                budgetTotalCents = 400_000,
            )
            syncRepository.createProjectStep(projectId, "Get 3 paver quotes", "Dan - 2 of 3 in", done = true, orderIdx = 0)
            syncRepository.createProjectStep(projectId, "Order pavers", "Home Depot", done = true, orderIdx = 1)
            syncRepository.createProjectStep(projectId, "Rent the plate compactor", "this weekend", orderIdx = 2)
            syncRepository.createProjectStep(projectId, "Lay the patio base", "Dan + Noah - Saturday", orderIdx = 3)
            syncRepository.createProjectStep(projectId, "Plant the border beds", "Christina + Addison", orderIdx = 4)
            syncRepository.createProjectSupplyItem(projectId, "Pavers", quantity = 200)
            syncRepository.createProjectSupplyItem(projectId, "Paver base gravel", quantity = 10)
            syncRepository.createProjectSupplyItem(projectId, "Landscape edging", quantity = 6)

            val vacationId = syncRepository.createProject(
                name = "Smoky Mountains trip",
                budgetSpentCents = 60_000,
                budgetTotalCents = 150_000,
                kind = "vacation",
                startDate = "2026-08-03",
                endDate = "2026-08-10",
            )
            syncRepository.createProjectStep(vacationId, "Drive to the cabin", "Fri afternoon", orderIdx = 0)
            syncRepository.createProjectStep(vacationId, "Hike Laurel Falls", "Saturday", orderIdx = 1)
            syncRepository.createProjectStep(vacationId, "Gatlinburg day", "Sunday", orderIdx = 2)
            syncRepository.createProjectSupplyItem(vacationId, "Sunscreen", quantity = 2)
            syncRepository.createProjectSupplyItem(vacationId, "Hiking boots", quantity = 4)
            syncRepository.createProjectSupplyItem(vacationId, "Trail snacks", quantity = 12)
        }
    }

    fun toggleArchivedView() {
        showArchived.value = !showArchived.value
        selectedId.value = null
    }

    fun setStatus(project: Project, status: String) {
        viewModelScope.launch {
            syncRepository.updateProject(project.copy(status = status))
            selectedId.value = null
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            syncRepository.deleteProject(project.id)
            selectedId.value = null
        }
    }

    fun selectProject(id: String) {
        selectedId.value = id
    }

    fun addProject(name: String, kind: String, startDate: String?, endDate: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val isVacation = kind == "vacation"
        viewModelScope.launch {
            val id = syncRepository.createProject(
                name = trimmed,
                kind = if (isVacation) "vacation" else "project",
                startDate = if (isVacation) startDate?.trim()?.ifEmpty { null } else null,
                endDate = if (isVacation) endDate?.trim()?.ifEmpty { null } else null,
            )
            selectedId.value = id
        }
    }

    fun toggleStep(step: ProjectStep) {
        viewModelScope.launch {
            syncRepository.updateProjectStep(step.copy(done = !step.done))
        }
    }

    fun addStep(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val project = uiState.value.project ?: return
        val nextIdx = (uiState.value.steps.maxOfOrNull { it.orderIdx } ?: -1) + 1
        viewModelScope.launch {
            syncRepository.createProjectStep(
                projectId = project.id,
                name = trimmed,
                orderIdx = nextIdx,
            )
        }
    }

    fun addSupply(name: String, qty: Int) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val project = uiState.value.project ?: return
        viewModelScope.launch {
            syncRepository.createProjectSupplyItem(
                projectId = project.id,
                name = trimmed,
                quantity = if (qty < 1) 1 else qty,
            )
        }
    }

    fun setSupplyQuantity(supply: ProjectSupplyItem, quantity: Int) {
        if (quantity < 1 || quantity == supply.quantity) return
        viewModelScope.launch {
            syncRepository.updateProjectSupplyItem(supply.copy(quantity = quantity))
            supply.groceryItemId?.let { shoppingListRepository.adjustQuantity(it, quantity - supply.quantity) }
        }
    }

    fun pushSupplyToGrocery(supply: ProjectSupplyItem) {
        if (supply.groceryItemId != null) return
        viewModelScope.launch {
            val groceryItemId = shoppingListRepository.addOrMerge(supply.name, supply.quantity.toString()) ?: return@launch
            syncRepository.updateProjectSupplyItem(supply.copy(groceryItemId = groceryItemId))
        }
    }

    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_ARCHIVED = "archived"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                ProjectsViewModel(syncRepository = app.syncRepository, shoppingListRepository = app.shoppingListRepository)
            }
        }
    }
}
