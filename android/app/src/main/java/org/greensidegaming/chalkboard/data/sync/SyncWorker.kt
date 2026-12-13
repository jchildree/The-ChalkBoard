package org.greensidegaming.chalkboard.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.greensidegaming.chalkboard.ChalkboardApp
import java.util.concurrent.TimeUnit

class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ChalkboardApp ?: return Result.failure()
        return if (syncAll(app)) Result.success() else Result.retry()
    }

    companion object {
    /** One full push and pull of every feature; false if any part failed. */
    suspend fun syncAll(app: ChalkboardApp): Boolean {
        val itemsOk = app.syncRepository.sync()
        val calendarOk = app.syncRepository.syncCalendar()
        val projectsOk = app.syncRepository.syncProjects()
        val recipesOk = app.syncRepository.syncRecipes()
        val requestsOk = app.syncRepository.syncRequests()
        val filesOk = runCatching { app.documentFiles.uploadPending() }.getOrDefault(false)
        val documentsOk = app.syncRepository.syncDocuments()
        val tasksOk = app.syncRepository.syncTasks()
        val allergensOk = app.syncRepository.syncAllergens()
        val healthLogsOk = app.syncRepository.syncHealthLogs()
        val shoppingOk = runCatching { app.shoppingListRepository.sync() }.getOrDefault(false)
        val workoutsOk = runCatching { app.workoutRepository.sync() }.getOrDefault(false)
        val pantryOk = runCatching { app.pantryRepository.sync() }.getOrDefault(false)
        runCatching { app.mealPlanRepository.sync() }
        org.greensidegaming.chalkboard.widget.updateWidgets(app)
        return shoppingOk && itemsOk && calendarOk && projectsOk && recipesOk && requestsOk && documentsOk && tasksOk && allergensOk && healthLogsOk && workoutsOk && pantryOk && filesOk
    }

        private const val PERIODIC_WORK = "chalkboard-sync-periodic"
        private const val ONE_SHOT_WORK = "chalkboard-sync-oneshot"

        private val connected = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(connected)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun syncNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(connected)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
