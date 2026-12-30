package com.michaldrabik.ui_base.mdblist

import android.content.SharedPreferences
import androidx.work.WorkManager
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListConnected
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_model.MdbListSyncSchedule
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class MdbListAccount @Inject constructor(
  private val session: MdbListSession,
  private val settings: SettingsRepository,
  private val local: LocalDataSource,
  private val workManager: WorkManager,
  private val events: EventsManager,
  @Named("networkPreferences") private val preferences: SharedPreferences,
) {
  val syncLock = Mutex()

  suspend fun checkOnOpen() {
    if (shouldCheck(foreground = true)) MdbListSyncWorker.scheduleCheck(workManager)
    if (session.isAuthorized() && !session.hasProfile) {
      try {
        session.refreshProfile()
      } catch (error: Exception) {
        rethrowCancellation(error)
      }
    }
  }

  suspend fun setAutomaticImport(enabled: Boolean) {
    val schedule = if (enabled) MdbListSyncSchedule.AUTOMATIC else MdbListSyncSchedule.OFF
    settings.update(settings.load().copy(mdbListSyncSchedule = schedule))
    MdbListSyncWorker.schedulePeriodic(workManager, schedule, cancelExisting = true)
    if (enabled) checkOnOpen()
  }

  internal suspend fun shouldCheck(foreground: Boolean): Boolean {
    if (!session.isAuthorized() || settings.load().mdbListSyncSchedule == MdbListSyncSchedule.OFF) return false
    val lastSync = preferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0)
    val lastAttempt = if (foreground) preferences.getLong(MdbListSyncWorker.LAST_OPEN_CHECK, 0) else 0
    return SyncPolicy.shouldCheck(
      now = nowUtcMillis(),
      last = maxOf(lastSync, lastAttempt),
      limit = session.dailyLimit,
      remaining = session.remaining,
      reset = session.resetAt,
      retry = session.retryAt,
      foreground = foreground,
    )
  }

  suspend fun connect(url: String) {
    syncLock.withLock {
      check(!session.isAuthorized())
      session.authorize(url)
      preferences
        .edit()
        .putString(MdbListUploads.CONNECTION, UUID.randomUUID().toString())
        .putBoolean(MdbListUploads.INITIAL_REVIEW, true)
        .apply()
      resetSync(connected = true)
      events.sendEvent(MdbListConnected)
      MdbListSyncWorker.scheduleCheck(workManager)
    }
  }

  suspend fun disconnect() {
    workManager.cancelAllWorkByTag(MdbListSyncWorker.TAG_ID)
    QuickSyncWorker.cancel(workManager)
    syncLock.withLock {
      try {
        session.revoke()
      } finally {
        resetSync(connected = false)
      }
    }
  }

  private suspend fun resetSync(connected: Boolean) {
    local.mdbListSyncLog.clearAccount()
    local.mdbListSyncQueue.deleteAll()
    val schedule = if (connected) MdbListSyncSchedule.AUTOMATIC else MdbListSyncSchedule.OFF
    settings.update(
      settings.load().copy(
        mdbListQuickSyncEnabled = connected,
        mdbListQuickRemoveEnabled = connected,
        mdbListSyncSchedule = schedule,
      ),
    )
    MdbListSyncWorker.schedulePeriodic(workManager, schedule, cancelExisting = true)
  }
}
