package com.chalkboard.app.data.sync

import com.chalkboard.app.data.tasks.toggleDoneDay
import java.time.LocalDate
import com.chalkboard.app.data.calendar.CalendarEvent
import com.chalkboard.app.data.calendar.CalendarEventDao
import com.chalkboard.app.data.calendar.CalendarEventDto
import com.chalkboard.app.data.calendar.CalendarMerge
import com.chalkboard.app.data.calendar.CalendarPendingMutationDao
import com.chalkboard.app.data.calendar.CalendarPendingMutationEntity
import com.chalkboard.app.data.calendar.CalendarState
import com.chalkboard.app.data.calendar.CalendarSyncRequest
import com.chalkboard.app.data.calendar.CalendarSyncState
import com.chalkboard.app.data.calendar.CalendarSyncStateDao
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.cookbook.RecipeDto
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.data.cookbook.RecipePendingMutationDao
import com.chalkboard.app.data.cookbook.RecipePendingMutationEntity
import com.chalkboard.app.data.cookbook.RecipeSyncRequest
import com.chalkboard.app.data.cookbook.RecipeSyncState
import com.chalkboard.app.data.cookbook.RecipeSyncStateDao
import com.chalkboard.app.data.projects.PROJECT_ENTITY_PROJECT
import com.chalkboard.app.data.projects.PROJECT_ENTITY_STEP
import com.chalkboard.app.data.projects.PROJECT_ENTITY_SUPPLY
import com.chalkboard.app.data.projects.Project
import com.chalkboard.app.data.projects.ProjectDao
import com.chalkboard.app.data.projects.ProjectDto
import com.chalkboard.app.data.projects.ProjectPendingMutationDao
import com.chalkboard.app.data.projects.ProjectPendingMutationEntity
import com.chalkboard.app.data.projects.ProjectStep
import com.chalkboard.app.data.projects.ProjectStepDao
import com.chalkboard.app.data.projects.ProjectStepDto
import com.chalkboard.app.data.projects.ProjectSupplyItem
import com.chalkboard.app.data.projects.ProjectSupplyItemDao
import com.chalkboard.app.data.projects.ProjectSupplyItemDto
import com.chalkboard.app.data.projects.ProjectSyncRequest
import com.chalkboard.app.data.projects.ProjectSyncState
import com.chalkboard.app.data.projects.ProjectSyncStateDao
import com.chalkboard.app.data.inbox.DocumentPendingMutationDao
import com.chalkboard.app.data.inbox.DocumentPendingMutationEntity
import com.chalkboard.app.data.inbox.DocumentSyncRequest
import com.chalkboard.app.data.inbox.DocumentSyncState
import com.chalkboard.app.data.inbox.DocumentSyncStateDao
import com.chalkboard.app.data.inbox.PaperDao
import com.chalkboard.app.data.inbox.PaperEntity
import com.chalkboard.app.data.inbox.PaperKind
import com.chalkboard.app.data.inbox.PaperStatus
import com.chalkboard.app.data.inbox.documentSettled
import com.chalkboard.app.data.tasks.TaskDao
import com.chalkboard.app.data.tasks.TaskEntity
import com.chalkboard.app.data.tasks.TaskPendingMutationDao
import com.chalkboard.app.data.tasks.TaskPendingMutationEntity
import com.chalkboard.app.data.tasks.TaskSyncRequest
import com.chalkboard.app.data.tasks.TaskSyncState
import com.chalkboard.app.data.tasks.TaskSyncStateDao
import com.chalkboard.app.data.tasks.mergeIncomingTask
import com.chalkboard.app.data.tasks.taskSettled
import com.chalkboard.app.data.tasks.toDto as taskToDto
import com.chalkboard.app.data.inbox.mergeIncomingDocument
import com.chalkboard.app.data.inbox.toDto
import com.chalkboard.app.data.inbox.RequestDao
import com.chalkboard.app.data.inbox.RequestDto
import com.chalkboard.app.data.inbox.RequestEntity
import com.chalkboard.app.data.inbox.RequestPendingMutationDao
import com.chalkboard.app.data.inbox.RequestPendingMutationEntity
import com.chalkboard.app.data.inbox.RequestStatus
import com.chalkboard.app.data.inbox.RequestSyncRequest
import com.chalkboard.app.data.inbox.RequestSyncState
import com.chalkboard.app.data.inbox.RequestSyncStateDao
import com.chalkboard.app.data.cookbook.allergen.AllergensDto
import com.chalkboard.app.data.cookbook.allergen.AllergenPrefs
import com.chalkboard.app.data.cookbook.allergen.AllergenPendingMutationDao
import com.chalkboard.app.data.cookbook.allergen.AllergenPendingMutationEntity
import com.chalkboard.app.data.health.HealthLogsSyncRequest
import com.chalkboard.app.data.health.HealthLogsSyncState
import com.chalkboard.app.data.health.HealthLogsSyncStateDao
import com.chalkboard.app.data.health.WalkDto
import com.chalkboard.app.data.health.WalkEntry
import com.chalkboard.app.data.health.WalkEntryDao
import com.chalkboard.app.data.health.WalkPendingMutationDao
import com.chalkboard.app.data.health.WalkPendingMutationEntity
import com.chalkboard.app.data.health.WeightDto
import com.chalkboard.app.data.health.WeightEntry
import com.chalkboard.app.data.health.WeightEntryDao
import com.chalkboard.app.data.health.WeightPendingMutationDao
import com.chalkboard.app.data.health.WeightPendingMutationEntity
import com.chalkboard.app.data.inbox.ocr.OcrLineItem
import com.chalkboard.app.data.inbox.ocr.OcrRequest
import com.chalkboard.app.data.inbox.ocr.ScanLimitException
import com.chalkboard.app.data.inbox.ocr.toDomain
import com.chalkboard.app.data.remote.ChalkboardApi
import android.util.Base64
import kotlinx.coroutines.flow.Flow
import java.util.UUID

interface PendingMutationCleaner {
    suspend fun clearAllPending()
}

class SyncRepository(
    private val api: ChalkboardApi,
    private val itemDao: ItemDao,
    private val pendingDao: PendingMutationDao,
    private val syncStateDao: SyncStateDao,
    private val calendarDao: CalendarEventDao,
    private val calendarPendingDao: CalendarPendingMutationDao,
    private val calendarSyncStateDao: CalendarSyncStateDao,
    private val projectDao: ProjectDao,
    private val projectStepDao: ProjectStepDao,
    private val projectSupplyItemDao: ProjectSupplyItemDao,
    private val projectPendingDao: ProjectPendingMutationDao,
    private val projectSyncStateDao: ProjectSyncStateDao,
    private val recipeDao: RecipeDao,
    private val recipePendingDao: RecipePendingMutationDao,
    private val recipeSyncStateDao: RecipeSyncStateDao,
    private val requestDao: RequestDao,
    private val requestPendingDao: RequestPendingMutationDao,
    private val requestSyncStateDao: RequestSyncStateDao,
    private val paperDao: PaperDao,
    private val documentPendingDao: DocumentPendingMutationDao,
    private val documentSyncStateDao: DocumentSyncStateDao,
    private val taskDao: TaskDao,
    private val taskPendingDao: TaskPendingMutationDao,
    private val taskSyncStateDao: TaskSyncStateDao,
    private val allergenPrefs: AllergenPrefs,
    private val allergenPendingDao: AllergenPendingMutationDao,
    private val walkDao: WalkEntryDao,
    private val weightDao: WeightEntryDao,
    private val walkPendingDao: WalkPendingMutationDao,
    private val weightPendingDao: WeightPendingMutationDao,
    private val healthLogsSyncStateDao: HealthLogsSyncStateDao,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val onLocalMutation: () -> Unit = {},
) : PendingMutationCleaner {
    override suspend fun clearAllPending() {
        pendingDao.clearAll()
        calendarPendingDao.clearAll()
        recipePendingDao.clearAll()
        projectPendingDao.clearAll()
        requestPendingDao.clearAll()
        documentPendingDao.clearAll()
        taskPendingDao.clearAll()
        walkPendingDao.clearAll()
        weightPendingDao.clearAll()
        syncStateDao.clear()
        calendarSyncStateDao.clear()
        projectSyncStateDao.clear()
        recipeSyncStateDao.clear()
        requestSyncStateDao.clear()
        documentSyncStateDao.clear()
        taskSyncStateDao.clear()
        healthLogsSyncStateDao.clear()
        allergenPendingDao.clearAll()
    }

    val items: Flow<List<ItemEntity>> = itemDao.observeActive()

    val calendarEvents: Flow<List<CalendarEvent>> = calendarDao.observeAll()

    val projects: Flow<List<Project>> = projectDao.observeAll()

    val projectSteps: Flow<List<ProjectStep>> = projectStepDao.observeAll()

    val projectSupplyItems: Flow<List<ProjectSupplyItem>> = projectSupplyItemDao.observeAll()

    val recipes: Flow<List<RecipeEntity>> = recipeDao.observeAll()

    suspend fun create(name: String, quantity: Int = 1): String {
        val ts = now()
        val id = UUID.randomUUID().toString()
        val entity = ItemEntity(
            id = id,
            name = name,
            nameTs = ts,
            checked = false,
            checkedTs = ts,
            quantity = quantity,
            quantityTs = ts,
            deleted = false,
            deletedTs = ts,
            rowVersion = 0,
        )
        itemDao.upsert(entity)
        markPending(id)
        return id
    }

    suspend fun scanReceipt(imageBytes: ByteArray, mediaType: String): List<OcrLineItem>? {
        return try {
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val resp = api.scanReceipt(OcrRequest(imageBase64 = b64, mediaType = mediaType))
            if (resp.code() == 429) {
                val raw = resp.errorBody()?.string().orEmpty()
                throw ScanLimitException(if (raw.contains("\"weekly\"")) "weekly" else "daily")
            }
            val body = resp.body()
            if (!resp.isSuccessful || body == null) null
            else body.items.map { it.toDomain() }
        } catch (e: ScanLimitException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    suspend fun legacyGroceryItem(id: String): ItemEntity? = itemDao.findById(id)

    suspend fun rename(id: String, name: String) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(name = name, nameTs = now()))
        markPending(id)
    }

    suspend fun setChecked(id: String, checked: Boolean) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(checked = checked, checkedTs = now()))
        markPending(id)
    }

    suspend fun setQuantity(id: String, quantity: Int) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(quantity = quantity, quantityTs = now()))
        markPending(id)
    }

    suspend fun delete(id: String) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(deleted = true, deletedTs = now()))
        markPending(id)
    }

    private suspend fun markPending(id: String) {
        pendingDao.enqueue(PendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun sync(): Boolean {
        val pendingIds = pendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> itemDao.findById(id)?.toDto() }
        val since = syncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.sync(SyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.items) {
            val local = itemDao.findById(dto.id)
            val merged = ItemMerge.merge(local?.toState(), dto.toState())
            itemDao.upsert(merged.toEntity())
        }

        for (id in pendingIds) {
            val serverDto = response.items.firstOrNull { it.id == id } ?: continue
            val merged = itemDao.findById(id) ?: continue
            if (ItemMerge.serverHasCaughtUp(merged.toState(), serverDto.toState())) {
                pendingDao.clear(id)
            }
        }

        syncStateDao.save(SyncState(cursor = response.cursor))
        return true
    }

    suspend fun createCalendarEvent(
        title: String,
        startsAt: Long,
        endsAt: Long,
        priority: Int = 0,
        kind: String = "normal",
        isAppointment: Boolean = false,
        provider: String = "",
        driver: String = "",
        prepNotes: String = "",
    ): String {
        val ts = now()
        val id = UUID.randomUUID().toString()
        val event = CalendarEvent(
            id = id,
            title = title,
            titleTs = ts,
            startsAt = startsAt,
            startsAtTs = ts,
            endsAt = endsAt,
            endsAtTs = ts,
            priority = priority,
            priorityTs = ts,
            kind = kind,
            kindTs = ts,
            isAppointment = isAppointment,
            isAppointmentTs = ts,
            provider = provider,
            providerTs = ts,
            driver = driver,
            driverTs = ts,
            prepNotes = prepNotes,
            prepNotesTs = ts,
            autoShifted = false,
            autoShiftedTs = ts,
            deleted = false,
            deletedTs = ts,
            source = "native",
            externalId = null,
            rowVersion = 0,
        )
        calendarDao.upsert(event)
        markCalendarPending(event)
        return id
    }

    suspend fun updateCalendarEvent(event: CalendarEvent) {
        val current = calendarDao.findById(event.id) ?: return
        if (current.source == "google") return
        calendarDao.upsert(event)
        markCalendarPending(event)
    }

    suspend fun deleteCalendarEvent(id: String) {
        val current = calendarDao.findById(id) ?: return
        if (current.source == "google") return
        val updated = current.copy(deleted = true, deletedTs = now())
        calendarDao.upsert(updated)
        markCalendarPending(updated)
    }

    private suspend fun markCalendarPending(event: CalendarEvent) {
        if (event.source == "google") return
        calendarPendingDao.enqueue(CalendarPendingMutationEntity(event.id))
        onLocalMutation()
    }

    suspend fun syncCalendar(): Boolean {
        val pendingIds = calendarPendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id ->
            calendarDao.findById(id)?.takeIf { it.source != "google" }?.toDto()
        }
        val since = calendarSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncCalendar(CalendarSyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.events) {
            val local = calendarDao.findById(dto.id)
            val merged = CalendarMerge.merge(local?.toState(), dto.toState())
            calendarDao.upsert(merged.toEntity())
        }

        for (id in pendingIds) {
            val serverDto = response.events.firstOrNull { it.id == id } ?: continue
            val merged = calendarDao.findById(id) ?: continue
            if (CalendarMerge.serverHasCaughtUp(merged.toState(), serverDto.toState())) {
                calendarPendingDao.clear(id)
            }
        }

        calendarSyncStateDao.save(CalendarSyncState(cursor = response.cursor))
        return true
    }

    suspend fun createProject(
        name: String,
        budgetSpentCents: Int = 0,
        budgetTotalCents: Int = 0,
        kind: String = "project",
        startDate: String? = null,
        endDate: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val project = Project(
            id = id,
            name = name,
            budgetSpentCents = budgetSpentCents,
            budgetTotalCents = budgetTotalCents,
            kind = kind,
            startDate = startDate,
            endDate = endDate,
            updatedTs = now(),
            deleted = false,
            rowVersion = 0,
        )
        projectDao.upsert(project)
        markProjectPending(PROJECT_ENTITY_PROJECT, id)
        return id
    }

    suspend fun updateProject(project: Project) {
        projectDao.findById(project.id) ?: return
        projectDao.upsert(project.copy(updatedTs = now()))
        markProjectPending(PROJECT_ENTITY_PROJECT, project.id)
    }

    suspend fun deleteProject(id: String) {
        val current = projectDao.findById(id) ?: return
        projectDao.upsert(current.copy(deleted = true, updatedTs = now()))
        markProjectPending(PROJECT_ENTITY_PROJECT, id)
    }

    suspend fun createProjectStep(
        projectId: String,
        name: String,
        note: String = "",
        done: Boolean = false,
        orderIdx: Int = 0,
    ): String {
        val id = UUID.randomUUID().toString()
        val step = ProjectStep(
            id = id,
            projectId = projectId,
            name = name,
            note = note,
            done = done,
            orderIdx = orderIdx,
            updatedTs = now(),
            deleted = false,
            rowVersion = 0,
        )
        projectStepDao.upsert(step)
        markProjectPending(PROJECT_ENTITY_STEP, id)
        return id
    }

    suspend fun updateProjectStep(step: ProjectStep) {
        projectStepDao.findById(step.id) ?: return
        projectStepDao.upsert(step.copy(updatedTs = now()))
        markProjectPending(PROJECT_ENTITY_STEP, step.id)
    }

    suspend fun deleteProjectStep(id: String) {
        val current = projectStepDao.findById(id) ?: return
        projectStepDao.upsert(current.copy(deleted = true, updatedTs = now()))
        markProjectPending(PROJECT_ENTITY_STEP, id)
    }

    suspend fun createProjectSupplyItem(
        projectId: String,
        name: String,
        quantity: Int = 1,
        groceryItemId: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val item = ProjectSupplyItem(
            id = id,
            projectId = projectId,
            name = name,
            quantity = quantity,
            groceryItemId = groceryItemId,
            updatedTs = now(),
            deleted = false,
            rowVersion = 0,
        )
        projectSupplyItemDao.upsert(item)
        markProjectPending(PROJECT_ENTITY_SUPPLY, id)
        return id
    }

    suspend fun updateProjectSupplyItem(item: ProjectSupplyItem) {
        projectSupplyItemDao.findById(item.id) ?: return
        projectSupplyItemDao.upsert(item.copy(updatedTs = now()))
        markProjectPending(PROJECT_ENTITY_SUPPLY, item.id)
    }

    suspend fun deleteProjectSupplyItem(id: String) {
        val current = projectSupplyItemDao.findById(id) ?: return
        projectSupplyItemDao.upsert(current.copy(deleted = true, updatedTs = now()))
        markProjectPending(PROJECT_ENTITY_SUPPLY, id)
    }

    private suspend fun markProjectPending(entityType: String, entityId: String) {
        projectPendingDao.enqueue(ProjectPendingMutationEntity(entityType, entityId))
        onLocalMutation()
    }

    suspend fun syncProjects(): Boolean {
        val pending = projectPendingDao.pending()
        val projectMutations = pending
            .filter { it.entityType == PROJECT_ENTITY_PROJECT }
            .mapNotNull { projectDao.findById(it.entityId)?.toDto() }
        val stepMutations = pending
            .filter { it.entityType == PROJECT_ENTITY_STEP }
            .mapNotNull { projectStepDao.findById(it.entityId)?.toDto() }
        val supplyMutations = pending
            .filter { it.entityType == PROJECT_ENTITY_SUPPLY }
            .mapNotNull { projectSupplyItemDao.findById(it.entityId)?.toDto() }
        val since = projectSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncProjects(
                ProjectSyncRequest(
                    since = since,
                    projects = projectMutations,
                    steps = stepMutations,
                    supplies = supplyMutations,
                ),
            )
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.projects) {
            val local = projectDao.findById(dto.id)
            if (local == null || dto.updatedTs > local.updatedTs) {
                projectDao.upsert(dto.toEntity())
            }
        }
        for (dto in response.steps) {
            val local = projectStepDao.findById(dto.id)
            if (local == null || dto.updatedTs > local.updatedTs) {
                projectStepDao.upsert(dto.toEntity())
            }
        }
        for (dto in response.supplies) {
            val local = projectSupplyItemDao.findById(dto.id)
            if (local == null || dto.updatedTs > local.updatedTs) {
                projectSupplyItemDao.upsert(dto.toEntity())
            }
        }

        for (mutation in pending) {
            when (mutation.entityType) {
                PROJECT_ENTITY_PROJECT -> {
                    val serverDto = response.projects.firstOrNull { it.id == mutation.entityId } ?: continue
                    val local = projectDao.findById(mutation.entityId) ?: continue
                    if (serverDto.updatedTs >= local.updatedTs) {
                        projectPendingDao.clear(mutation.entityType, mutation.entityId)
                    }
                }
                PROJECT_ENTITY_STEP -> {
                    val serverDto = response.steps.firstOrNull { it.id == mutation.entityId } ?: continue
                    val local = projectStepDao.findById(mutation.entityId) ?: continue
                    if (serverDto.updatedTs >= local.updatedTs) {
                        projectPendingDao.clear(mutation.entityType, mutation.entityId)
                    }
                }
                PROJECT_ENTITY_SUPPLY -> {
                    val serverDto = response.supplies.firstOrNull { it.id == mutation.entityId } ?: continue
                    val local = projectSupplyItemDao.findById(mutation.entityId) ?: continue
                    if (serverDto.updatedTs >= local.updatedTs) {
                        projectPendingDao.clear(mutation.entityType, mutation.entityId)
                    }
                }
            }
        }

        projectSyncStateDao.save(ProjectSyncState(cursor = response.cursor))
        return true
    }

    suspend fun createRecipe(
        title: String,
        description: String = "",
        minutes: Int = 0,
        ingredients: List<String> = emptyList(),
        steps: List<String> = emptyList(),
        allergens: List<String> = emptyList(),
        cuisine: String = "",
        protein: String = "",
        cookSource: String = "",
        imageUrl: String = "",
        id: String = UUID.randomUUID().toString(),
    ): String {
        val recipe = RecipeEntity(
            id = id,
            title = title,
            description = description,
            minutes = minutes,
            ingredients = ingredients,
            steps = steps,
            allergens = allergens,
            cuisine = cuisine,
            protein = protein,
            cookSource = cookSource,
            imageUrl = imageUrl,
            parsed = null,
            updatedTs = now(),
            deleted = false,
            rowVersion = 0,
        )
        recipeDao.upsert(recipe)
        markRecipePending(id)
        return id
    }

    suspend fun updateRecipe(recipe: RecipeEntity) {
        recipeDao.findById(recipe.id) ?: return
        recipeDao.upsert(recipe.copy(updatedTs = now()))
        markRecipePending(recipe.id)
    }

    suspend fun deleteRecipe(id: String) {
        val current = recipeDao.findById(id) ?: return
        recipeDao.upsert(current.copy(deleted = true, updatedTs = now()))
        markRecipePending(id)
    }

    private suspend fun markRecipePending(id: String) {
        recipePendingDao.enqueue(RecipePendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun syncRecipes(): Boolean {
        val pendingIds = recipePendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> recipeDao.findById(id)?.toDto() }
        val since = recipeSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncRecipes(RecipeSyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.recipes) {
            val local = recipeDao.findById(dto.id)
            // >= so the saving phone also gets the server's parsed steps and filled fields.
            if (local == null || dto.updatedTs >= local.updatedTs) {
                recipeDao.upsert(dto.toEntity())
            }
        }

        for (id in pendingIds) {
            val serverDto = response.recipes.firstOrNull { it.id == id } ?: continue
            val local = recipeDao.findById(id) ?: continue
            if (serverDto.updatedTs >= local.updatedTs) {
                recipePendingDao.clear(id)
            }
        }

        recipeSyncStateDao.save(RecipeSyncState(cursor = response.cursor))
        return true
    }

    suspend fun createRequest(text: String, requestedBy: String, id: String = UUID.randomUUID().toString()): String {
        val ts = now()
        requestDao.upsert(
            RequestEntity(
                id = id,
                text = text,
                requestedBy = requestedBy,
                status = RequestStatus.PENDING,
                createdAt = ts,
                updatedTs = ts,
                deleted = false,
                rowVersion = 0,
            )
        )
        markRequestPending(id)
        return id
    }

    suspend fun setRequestStatus(id: String, status: RequestStatus) {
        val current = requestDao.findById(id) ?: return
        requestDao.upsert(current.copy(status = status, updatedTs = now()))
        markRequestPending(id)
    }

    private suspend fun markRequestPending(id: String) {
        requestPendingDao.enqueue(RequestPendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun syncRequests(): Boolean {
        val pendingIds = requestPendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> requestDao.findById(id)?.toDto() }
        val since = requestSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncRequests(RequestSyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.requests) {
            val local = requestDao.findById(dto.id)
            if (local == null || dto.updatedTs > local.updatedTs) {
                requestDao.upsert(dto.toEntity(local?.createdAt ?: dto.updatedTs))
            }
        }

        for (id in pendingIds) {
            val serverDto = response.requests.firstOrNull { it.id == id } ?: continue
            val local = requestDao.findById(id) ?: continue
            if (serverDto.updatedTs >= local.updatedTs) {
                requestPendingDao.clear(id)
            }
        }

        requestSyncStateDao.save(RequestSyncState(cursor = response.cursor))
        return true
    }

    suspend fun createDocument(title: String, kind: PaperKind, id: String = UUID.randomUUID().toString()): String {
        val ts = now()
        paperDao.upsert(PaperEntity(id = id, kind = kind, status = PaperStatus.DRAFT, title = title, capturedAt = ts, updatedTs = ts))
        markDocumentPending(id)
        return id
    }

    suspend fun saveDocument(id: String, title: String, description: String, kind: PaperKind, files: String) {
        val current = paperDao.findById(id) ?: return
        paperDao.upsert(current.copy(title = title, description = description, kind = kind, files = files, updatedTs = now()))
        markDocumentPending(id)
    }

    suspend fun confirmDocument(id: String) {
        val current = paperDao.findById(id) ?: return
        paperDao.upsert(current.copy(status = PaperStatus.CONFIRMED, updatedTs = now()))
        markDocumentPending(id)
    }

    suspend fun deleteDocument(id: String) {
        val current = paperDao.findById(id) ?: return
        paperDao.upsert(current.copy(deleted = true, updatedTs = now()))
        markDocumentPending(id)
    }

    private suspend fun markDocumentPending(id: String) {
        documentPendingDao.enqueue(DocumentPendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun syncDocuments(): Boolean {
        val pendingIds = documentPendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> paperDao.findById(id)?.toDto() }
        val since = documentSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncDocuments(DocumentSyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.documents) {
            mergeIncomingDocument(paperDao.findById(dto.id), dto)?.let { paperDao.upsert(it) }
        }

        for (id in pendingIds) {
            val serverDto = response.documents.firstOrNull { it.id == id } ?: continue
            val local = paperDao.findById(id) ?: continue
            if (documentSettled(local, serverDto)) documentPendingDao.clear(id)
        }

        documentSyncStateDao.save(DocumentSyncState(cursor = response.cursor))
        return true
    }

    suspend fun createTask(name: String, id: String = UUID.randomUUID().toString()): String {
        val ts = now()
        taskDao.upsert(TaskEntity(id = id, name = name, note = "", tag = "TODAY", done = false, createdAt = ts, updatedTs = ts))
        markTaskPending(id)
        return id
    }

    suspend fun toggleTask(id: String) {
        val current = taskDao.findById(id) ?: return
        taskDao.upsert(current.copy(done = !current.done, updatedTs = now()))
        markTaskPending(id)
    }

    suspend fun deleteTask(id: String) {
        val current = taskDao.findById(id) ?: return
        taskDao.upsert(current.copy(deleted = true, updatedTs = now()))
        markTaskPending(id)
    }

    /** Creates the chore when id is null. */
    suspend fun saveChore(id: String?, name: String, assigneeId: String, assigneeName: String, days: Int) {
        val ts = now()
        val current = id?.let { taskDao.findById(it) }
            ?: TaskEntity(id = UUID.randomUUID().toString(), name = "", note = "", tag = "CHORE", done = false, createdAt = ts)
        taskDao.upsert(
            current.copy(name = name, assigneeId = assigneeId, assigneeName = assigneeName, days = days, updatedTs = ts),
        )
        markTaskPending(current.id)
    }

    suspend fun toggleChoreDone(id: String, date: LocalDate) {
        val current = taskDao.findById(id) ?: return
        taskDao.upsert(current.copy(doneDays = toggleDoneDay(current.doneDays, date), updatedTs = now()))
        markTaskPending(id)
    }

    suspend fun clearDoneTasks() {
        taskDao.doneTasks().forEach { deleteTask(it.id) }
    }

    private suspend fun markTaskPending(id: String) {
        taskPendingDao.enqueue(TaskPendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun syncTasks(): Boolean {
        val pendingIds = taskPendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> taskDao.findById(id)?.taskToDto() }
        val since = taskSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncTasks(TaskSyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.tasks) {
            mergeIncomingTask(taskDao.findById(dto.id), dto)?.let { taskDao.upsert(it) }
        }

        for (id in pendingIds) {
            val serverDto = response.tasks.firstOrNull { it.id == id } ?: continue
            val local = taskDao.findById(id) ?: continue
            if (taskSettled(local, serverDto)) taskPendingDao.clear(id)
        }

        taskSyncStateDao.save(TaskSyncState(cursor = response.cursor))
        return true
    }

    suspend fun toggleAllergen(allergen: String) {
        allergenPrefs.toggle(allergen, now())
        allergenPendingDao.enqueue()
        onLocalMutation()
    }

    suspend fun syncAllergens(): Boolean {
        if (allergenPendingDao.hasPending() == 0) return true
        val (avoided, updatedTs) = allergenPrefs.snapshot()
        val response = try {
            val resp = api.syncAllergens(AllergensDto(allergens = avoided.joinToString("\n"), updatedTs = updatedTs))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }
        val remote = response.allergens.split("\n").filter { it.isNotBlank() }.toSet()
        allergenPrefs.applyRemote(remote, response.updatedTs)
        allergenPendingDao.clearAll()
        return true
    }

    suspend fun logWalk(day: String, miles: Double, id: String = UUID.randomUUID().toString()): String {
        val ts = now()
        walkDao.upsert(WalkEntry(id = id, day = day, miles = miles, loggedAt = ts, updatedTs = ts, deleted = false, rowVersion = 0))
        walkPendingDao.enqueue(WalkPendingMutationEntity(id))
        onLocalMutation()
        return id
    }

    suspend fun logWeight(weightLbs: Double, id: String = UUID.randomUUID().toString()): String {
        val ts = now()
        weightDao.upsert(WeightEntry(id = id, weightLbs = weightLbs, loggedAt = ts, updatedTs = ts, deleted = false, rowVersion = 0))
        weightPendingDao.enqueue(WeightPendingMutationEntity(id))
        onLocalMutation()
        return id
    }

    suspend fun syncHealthLogs(): Boolean {
        val walkPending = walkPendingDao.pendingIds()
        val weightPending = weightPendingDao.pendingIds()
        val walkMuts = walkPending.mapNotNull { id -> walkDao.findById(id)?.toDto() }
        val weightMuts = weightPending.mapNotNull { id -> weightDao.findById(id)?.toDto() }
        val state = healthLogsSyncStateDao.state()
        val sinceWalks = state?.cursorWalks ?: 0L
        val sinceWeights = state?.cursorWeights ?: 0L

        val response = try {
            val resp = api.syncHealthLogs(
                HealthLogsSyncRequest(sinceWalks = sinceWalks, sinceWeights = sinceWeights, walks = walkMuts, weights = weightMuts)
            )
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.walks) {
            val local = walkDao.findById(dto.id)
            if (local == null || dto.updatedTs > local.updatedTs) walkDao.upsert(dto.toEntity())
        }
        for (dto in response.weights) {
            val local = weightDao.findById(dto.id)
            if (local == null || dto.updatedTs > local.updatedTs) weightDao.upsert(dto.toEntity())
        }

        for (id in walkPending) {
            val serverDto = response.walks.firstOrNull { it.id == id } ?: continue
            val local = walkDao.findById(id) ?: continue
            if (serverDto.updatedTs >= local.updatedTs) walkPendingDao.clear(id)
        }
        for (id in weightPending) {
            val serverDto = response.weights.firstOrNull { it.id == id } ?: continue
            val local = weightDao.findById(id) ?: continue
            if (serverDto.updatedTs >= local.updatedTs) weightPendingDao.clear(id)
        }

        healthLogsSyncStateDao.save(HealthLogsSyncState(cursorWalks = response.cursorWalks, cursorWeights = response.cursorWeights))
        return true
    }
}

private fun ItemEntity.toState() = ItemState(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

private fun ItemDto.toState() = ItemState(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

private fun ItemState.toEntity() = ItemEntity(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

// Push always sends row_version=0; the server owns version assignment.
private fun ItemEntity.toDto() = ItemDto(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = 0,
)

private fun CalendarEvent.toState() = CalendarState(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    documentIds = documentIds,
    documentIdsTs = documentIdsTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = rowVersion,
)

private fun CalendarEventDto.toState() = CalendarState(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    documentIds = documentIds,
    documentIdsTs = documentIdsTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = rowVersion,
)

private fun CalendarState.toEntity() = CalendarEvent(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    documentIds = documentIds,
    documentIdsTs = documentIdsTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = rowVersion,
)

private fun CalendarEvent.toDto() = CalendarEventDto(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    documentIds = documentIds,
    documentIdsTs = documentIdsTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = 0,
)

private fun ProjectDto.toEntity() = Project(
    id = id,
    name = name,
    budgetSpentCents = budgetSpentCents,
    budgetTotalCents = budgetTotalCents,
    kind = kind,
    startDate = startDate,
    endDate = endDate,
    status = status,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun Project.toDto() = ProjectDto(
    id = id,
    name = name,
    budgetSpentCents = budgetSpentCents,
    budgetTotalCents = budgetTotalCents,
    kind = kind,
    startDate = startDate,
    endDate = endDate,
    status = status,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)

private fun ProjectStepDto.toEntity() = ProjectStep(
    id = id,
    projectId = projectId,
    name = name,
    note = note,
    done = done,
    orderIdx = orderIdx,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun ProjectStep.toDto() = ProjectStepDto(
    id = id,
    projectId = projectId,
    name = name,
    note = note,
    done = done,
    orderIdx = orderIdx,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)

private fun ProjectSupplyItemDto.toEntity() = ProjectSupplyItem(
    id = id,
    projectId = projectId,
    name = name,
    quantity = quantity,
    groceryItemId = groceryItemId,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun ProjectSupplyItem.toDto() = ProjectSupplyItemDto(
    id = id,
    projectId = projectId,
    name = name,
    quantity = quantity,
    groceryItemId = groceryItemId,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)

private fun RecipeDto.toEntity() = RecipeEntity(
    id = id,
    title = title,
    description = description,
    minutes = minutes,
    ingredients = ingredients.split("\n").filter { it.isNotBlank() },
    steps = steps.split("\n").filter { it.isNotBlank() },
    allergens = allergens.split("\n").filter { it.isNotBlank() },
    cuisine = cuisine,
    protein = protein,
    cookSource = cookSource,
    parsed = parsed,
    isCommunity = isCommunity,
    imageUrl = imageUrl,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun RecipeEntity.toDto() = RecipeDto(
    id = id,
    title = title,
    description = description,
    minutes = minutes,
    cuisine = cuisine,
    protein = protein,
    ingredients = ingredients.joinToString("\n"),
    steps = steps.joinToString("\n"),
    allergens = allergens.joinToString("\n"),
    cookSource = cookSource,
    imageUrl = imageUrl,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)

private fun RequestDto.toEntity(createdAt: Long) = RequestEntity(
    id = id,
    text = text,
    requestedBy = requestedBy,
    status = RequestStatus.valueOf(status.uppercase()),
    createdAt = createdAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun RequestEntity.toDto() = RequestDto(
    id = id,
    text = text,
    requestedBy = requestedBy,
    status = status.name.lowercase(),
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)

private fun WalkDto.toEntity() = WalkEntry(
    id = id,
    day = day,
    miles = miles,
    loggedAt = loggedAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun WalkEntry.toDto() = WalkDto(
    id = id,
    day = day,
    miles = miles,
    loggedAt = loggedAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)

private fun WeightDto.toEntity() = WeightEntry(
    id = id,
    weightLbs = weightLbs,
    loggedAt = loggedAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun WeightEntry.toDto() = WeightDto(
    id = id,
    weightLbs = weightLbs,
    loggedAt = loggedAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = 0,
)
