package com.michaldrabik.ui_base.mdblist.quicksync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy.APPEND_OR_REPLACE
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListQuickSyncSuccess
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.mdblist.MdbListAccount
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit.SECONDS

@HiltWorker
class QuickSyncWorker @AssistedInject constructor(
  @Assisted context: Context,
  @Assisted workerParams: WorkerParameters,
  private val quickSync: QuickSyncRunner,
  private val session: MdbListSession,
  private val account: MdbListAccount,
  private val events: EventsManager,
) : CoroutineWorker(context, workerParams) {
  companion object {
    private const val TAG = "MDBLIST_QUICK_SYNC_WORK"

    fun schedule(workManager: WorkManager) {
      val request = OneTimeWorkRequestBuilder<QuickSyncWorker>()
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setInitialDelay(3, SECONDS)
        .build()
      workManager.enqueueUniqueWork(TAG, APPEND_OR_REPLACE, request)
    }

    fun cancel(workManager: WorkManager) {
      workManager.cancelUniqueWork(TAG)
    }
  }

  override suspend fun doWork() =
    account.syncLock.withLock {
      if (!session.isAuthorized()) return@withLock Result.success()
      try {
        val result = quickSync.run()
        if (result.rejected.isNotEmpty()) {
          events.sendEvent(MdbListSyncError)
        } else if (result.uploaded > 0) {
          events.sendEvent(MdbListQuickSyncSuccess(result.uploaded))
        }
        Result.success()
      } catch (error: Throwable) {
        rethrowCancellation(error)
        if (!session.isAuthorized()) {
          events.sendEvent(MdbListSyncAuthError)
          Result.failure()
        } else {
          if (runAttemptCount == 0) events.sendEvent(MdbListSyncError)
          Result.retry()
        }
      }
    }
}
