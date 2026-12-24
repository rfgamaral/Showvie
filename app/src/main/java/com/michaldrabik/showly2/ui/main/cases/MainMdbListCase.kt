package com.michaldrabik.showly2.ui.main.cases

import androidx.work.WorkManager
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.mdblist.MdbListSyncWorker
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class MainMdbListCase @Inject constructor(
  private val settingsRepository: SettingsRepository,
  private val quickSyncManager: QuickSyncManager,
  private val workManager: WorkManager,
) {

  suspend fun refreshMdbListSyncSchedule() {
    if (!settingsRepository.isInitialized()) return
    val schedule = settingsRepository.load().mdbListSyncSchedule
    MdbListSyncWorker.schedulePeriodic(workManager, schedule, cancelExisting = false)
  }

  suspend fun refreshMdbListQuickSync() {
    if (quickSyncManager.isAnyScheduled()) {
      QuickSyncWorker.schedule(workManager)
    }
  }
}
