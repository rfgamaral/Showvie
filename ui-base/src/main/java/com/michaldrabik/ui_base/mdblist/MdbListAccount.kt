package com.michaldrabik.ui_base.mdblist

import androidx.work.WorkManager
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListConnected
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import com.michaldrabik.ui_model.MdbListSyncSchedule
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MdbListAccount @Inject constructor(
  private val session: MdbListSession,
  private val settings: SettingsRepository,
  private val local: LocalDataSource,
  private val workManager: WorkManager,
  private val events: EventsManager,
) {
  val syncLock = Mutex()

  suspend fun connect(url: String) {
    syncLock.withLock {
      check(!session.isAuthorized())
      session.authorize(url)
      resetSync(connected = true)
      events.sendEvent(MdbListConnected)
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
    local.mdbListSyncLog.deleteAll()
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
