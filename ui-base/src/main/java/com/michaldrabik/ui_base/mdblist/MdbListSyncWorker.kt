package com.michaldrabik.ui_base.mdblist

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.RejectedItemsException
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncResult
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.events.RatingRemindersChanged
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncRunner
import com.michaldrabik.ui_base.utilities.extensions.notificationManager
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_model.MdbListSyncSchedule
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit.MINUTES
import javax.inject.Named

@SuppressLint("MissingPermission")
@HiltWorker
class MdbListSyncWorker @AssistedInject constructor(
  @Assisted context: Context,
  @Assisted workerParams: WorkerParameters,
  private val account: MdbListAccount,
  private val session: MdbListSession,
  private val remote: MdbListApi,
  private val events: EventsManager,
  private val history: MdbListHistory,
  private val collection: MdbListCollection,
  private val lists: MdbListLists,
  private val ratings: MdbListRatings,
  private val ratingPrompts: RatingPromptsRepository,
  private val quickSync: QuickSyncRunner,
  private val uploads: MdbListUploads,
  private val syncStatus: MdbListSyncStatus,
  @Named("networkPreferences") private val preferences: SharedPreferences,
) : MdbListNotificationWorker(context, workerParams) {
  private class UploadChangedException : Exception()

  companion object {
    const val TAG_ID = "MDBLIST_SYNC_WORK_ID"
    internal const val KEY_LAST_SYNC_TIMESTAMP = "last_sync"
    internal const val LAST_OPEN_CHECK = "last_open_check"
    internal const val LAST_FAILED = "sync_failed"
    internal const val FAILED = "failed"
    internal const val UPLOAD_CHANGED = "changed"
    internal const val LAST_FULL_IMPORT = "last_full_import"
    private const val HISTORY_DATES = "history_dates"
    private const val PERIODIC = "MDBLIST_PERIODIC"
    private const val FOREGROUND = "MDBLIST_FOREGROUND"
    private const val MANUAL = "MDBLIST_MANUAL"
    private const val PROGRESS = 823
    private const val RESULT = 827
    private const val CONFIRMATION = "upload_confirmation"
    private const val AUTOMATIC = "automatic"
    private val network get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun scheduleOneOff(
      workManager: WorkManager,
      confirmation: ByteArray? = null,
    ) {
      val request = OneTimeWorkRequestBuilder<MdbListSyncWorker>()
        .setConstraints(network)
        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        .setInputData(workDataOf(CONFIRMATION to confirmation))
        .addTag(TAG_ID)
        .build()
      val policy = if (confirmation == null) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.APPEND_OR_REPLACE
      workManager.enqueueUniqueWork(MANUAL, policy, request)
    }

    internal fun scheduleCheck(workManager: WorkManager) {
      val request = OneTimeWorkRequestBuilder<MdbListSyncWorker>()
        .setConstraints(network)
        .setInputData(workDataOf(AUTOMATIC to true, FOREGROUND to true))
        .addTag(TAG_ID)
        .build()
      workManager.enqueueUniqueWork(FOREGROUND, ExistingWorkPolicy.KEEP, request)
    }

    fun schedulePeriodic(
      workManager: WorkManager,
      schedule: MdbListSyncSchedule,
      cancelExisting: Boolean,
    ) {
      if (cancelExisting || schedule == MdbListSyncSchedule.OFF) workManager.cancelUniqueWork(PERIODIC)
      if (schedule == MdbListSyncSchedule.OFF) {
        workManager.cancelUniqueWork(FOREGROUND)
        return
      }
      val request = PeriodicWorkRequestBuilder<MdbListSyncWorker>(15, MINUTES)
        .setConstraints(network)
        .setInitialDelay(15, MINUTES)
        .setInputData(workDataOf(AUTOMATIC to true))
        .addTag(TAG_ID)
        .build()
      workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }
  }

  override suspend fun getForegroundInfo() = ForegroundInfo(PROGRESS, createProgressNotification(null))

  override suspend fun doWork() =
    account.syncLock.withLock {
      val automatic = inputData.getBoolean(AUTOMATIC, false)
      val confirmation = inputData.getByteArray(CONFIRMATION)
      if (!session.isAuthorized()) {
        if (!automatic) events.sendEvent(MdbListSyncAuthError)
        return@withLock Result.failure()
      }
      val foreground = inputData.getBoolean(FOREGROUND, false)
      if (automatic && !account.shouldCheck(foreground)) return@withLock Result.success()
      if (foreground) preferences.edit().putLong(LAST_OPEN_CHECK, nowUtcMillis()).apply()
      var refreshWidgets = false
      try {
        syncStatus.sync.value = MdbListStatus.Sync(isUpload = confirmation != null)
        val pending = quickSync.run()
        val activity = remote.fetchSyncActivity()
        val versions = SyncPolicy.versions(activity)
        val full = !automatic || SyncPolicy.refreshAll(nowUtcMillis(), preferences.getLong(LAST_FULL_IMPORT, 0))
        val lastDates = preferences.getString(HISTORY_DATES, null)
        val dateVersion = listOf(activity.watched_at, activity.journal_at).joinToString()
        val refreshDates = full || lastDates != dateVersion

        suspend fun sync(
          key: String,
          message: Int,
          force: Boolean = full,
          run: suspend () -> Unit,
        ) {
          if (key in pending.rejected) return
          val version = versions.getValue(key)
          if (!force && version == preferences.getString(key, null)) return
          val status = context.getString(message)
          syncStatus.sync.update { it?.copy(step = status) }
          if (!automatic) notificationManager().notify(PROGRESS, createProgressNotification(status))
          if (key in listOf("history", "watchlist", "dropped")) refreshWidgets = true
          run()
          preferences.edit().putString(key, version).apply()
        }

        suspend fun releaseReminders() {
          if ("ratings" !in pending.rejected) {
            ratingPrompts.releaseImported()
            events.sendEvent(RatingRemindersChanged())
          }
        }

        sync("history", R.string.textSyncWatched, force = refreshDates) {
          history.sync(refreshDates, firstImport = lastDates == null)
          preferences.edit().putString(HISTORY_DATES, dateVersion).apply()
        }
        val earlyRatings = foreground && ratingPrompts.remindersEnabled
        if (earlyRatings) {
          sync("ratings", R.string.textSyncRatings, run = ratings::sync)
          releaseReminders()
        }
        sync("watchlist", R.string.textSyncWatchlist, run = collection::watchlist)
        sync("dropped", R.string.textSyncDropped, run = collection::status)
        if (!earlyRatings) sync("ratings", R.string.textSyncRatings, run = ratings::sync)
        sync("lists", R.string.textSyncLists, run = lists::sync)
        if (!earlyRatings) releaseReminders()
        if (pending.rejected.isNotEmpty()) throw RejectedItemsException()
        if (confirmation != null) {
          syncStatus.sync.update { it?.copy(step = context.getString(R.string.textMdbListUploading)) }
          if (!uploads.upload(confirmation)) throw UploadChangedException()
        }
        val now = nowUtcMillis()
        val editor = preferences.edit().putLong(KEY_LAST_SYNC_TIMESTAMP, now)
        editor.remove(LAST_FAILED)
        if (full) editor.putLong(LAST_FULL_IMPORT, now)
        editor.apply()
        events.sendEvent(MdbListSyncSuccess)
        if (confirmation != null) events.sendEvent(MdbListSyncResult(R.string.textMdbListUploadComplete))
        if (!automatic) notificationManager().notify(RESULT, createSuccessNotification())
        Result.success()
      } catch (error: Throwable) {
        rethrowCancellation(error)
        val connected = session.isAuthorized()
        if (connected) {
          val reason = if (error is UploadChangedException) UPLOAD_CHANGED else FAILED
          preferences.edit().putString(LAST_FAILED, reason).apply()
        }
        events.sendEvent(if (connected) MdbListSyncError else MdbListSyncAuthError)
        val isFirst = preferences.getLong(KEY_LAST_SYNC_TIMESTAMP, 0) == 0L
        if (connected && (!automatic || isFirst)) {
          val message = when {
            error is UploadChangedException -> R.string.textMdbListUploadChanged
            session.isRateLimited -> R.string.errorMdbListRequestLimit
            else -> R.string.textMdbListSyncError
          }
          events.sendEvent(MdbListSyncResult(message, isError = true))
        }
        if (!automatic) {
          val message = when {
            error is UploadChangedException -> R.string.textMdbListUploadChanged
            !connected -> R.string.errorMdbListAuthorization
            session.isRateLimited -> R.string.errorMdbListRequestLimit
            else -> R.string.textMdbListSyncErrorFull
          }
          notificationManager().notify(RESULT, createErrorNotification(message))
        }
        val retry = automatic && !foreground && connected && error !is RejectedItemsException
        if (retry) Result.retry() else Result.failure()
      } finally {
        syncStatus.sync.value = null
        if (refreshWidgets) (applicationContext as WidgetsProvider).requestAllWidgetsUpdate()
        if (!automatic) notificationManager().cancel(PROGRESS)
      }
    }
}
