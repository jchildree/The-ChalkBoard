package org.greensidegaming.chalkboard.data.health

import org.greensidegaming.chalkboard.data.sync.pushInBatches
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class WorkoutRepository(
    private val api: ChalkboardApi,
    private val dao: WorkoutDao,
    private val onLocalMutation: () -> Unit = {},
) {
    fun observeRecent(limit: Int = 50): Flow<List<WorkoutEntry>> = dao.observeRecent(limit)

    suspend fun add(name: String, minutes: Int, notes: String, day: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.upsert(
            WorkoutEntry(
                id = UUID.randomUUID().toString(),
                name = clean,
                day = day,
                minutes = minutes.coerceAtLeast(0),
                notes = notes.trim(),
                loggedAt = now,
                updatedTs = now,
            ),
        )
        onLocalMutation()
    }

    suspend fun update(id: String, name: String, minutes: Int, notes: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val entry = dao.get(id) ?: return
        dao.upsert(
            entry.copy(
                name = clean,
                minutes = minutes.coerceAtLeast(0),
                notes = notes.trim(),
                updatedTs = System.currentTimeMillis(),
                rowVersion = 0,
            ),
        )
        onLocalMutation()
    }

    // Soft delete so the removal reaches other devices.
    suspend fun remove(id: String) {
        val entry = dao.get(id) ?: return
        dao.upsert(entry.copy(deleted = true, updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
    }

    // On logout: an unsynced row must never upload into the next household.
    suspend fun clearLocal() {
        dao.clearEntries()
        dao.clearState()
    }

    suspend fun sync(): Boolean {
        val cursor = dao.cursor() ?: 0L
        val pending = dao.getPending().map { it.toDto() }
        val response = pushInBatches(pending) { api.syncWorkouts(WorkoutSyncRequest(since = cursor, mutations = it)) }
        val body = response.body()
        if (!response.isSuccessful || body == null) return false

        body.workouts.forEach { dto ->
            mergeIncomingWorkout(dao.get(dto.id), dto)?.let { dao.upsert(it) }
        }
        dao.saveState(WorkoutSyncState(cursor = body.cursor))
        return true
    }
}
