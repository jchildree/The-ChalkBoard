package org.greensidegaming.chalkboard.ui.chores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.family.FamilyRepository
import org.greensidegaming.chalkboard.data.family.MemberDto
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import org.greensidegaming.chalkboard.data.tasks.TaskEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Who is looking: parents manage chores, a kid only ticks their own. */
data class Viewer(val userId: String = "", val isParent: Boolean = false) {
    fun canTick(chore: TaskEntity) = isParent || chore.assigneeId == userId
}

class ChoresViewModel(
    chores: Flow<List<TaskEntity>>,
    userId: Flow<String?>,
    role: Flow<String?>,
    private val syncRepository: SyncRepository,
    private val familyRepository: FamilyRepository,
) : ViewModel() {

    val chores: StateFlow<List<TaskEntity>> =
        chores.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Nobody is a parent until the role is known.
    val viewer: StateFlow<Viewer> = combine(userId, role) { id, r -> Viewer(id.orEmpty(), r != null && r != "kid") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Viewer())

    private val _members = MutableStateFlow<List<MemberDto>>(emptyList())
    val members = _members.asStateFlow()

    private val _membersError = MutableStateFlow<String?>(null)
    val membersError = _membersError.asStateFlow()

    fun loadMembers() {
        viewModelScope.launch {
            val (list, error) = familyRepository.members()
            if (list.isNotEmpty()) _members.value = list
            _membersError.value = error
        }
    }

    fun save(id: String?, name: String, assignee: MemberDto, days: Int) {
        viewModelScope.launch {
            syncRepository.saveChore(id, name.trim(), assignee.id, assignee.displayName, days)
            if (id == null) org.greensidegaming.chalkboard.ads.Ads.afterUserAdd()
        }
    }

    fun toggle(chore: TaskEntity, date: LocalDate) {
        viewModelScope.launch { syncRepository.toggleChoreDone(chore.id, date) }
    }

    fun delete(id: String) {
        viewModelScope.launch { syncRepository.deleteTask(id) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                ChoresViewModel(
                    app.database.taskDao().observeChores(),
                    app.tokenStore.userId,
                    app.authRepository.role,
                    app.syncRepository,
                    app.familyRepository,
                )
            }
        }
    }
}
