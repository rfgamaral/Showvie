package com.michaldrabik.ui_base.mdblist

import android.content.Context
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncResult
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.events.RatingRemindersChanged
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncRunner
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class MdbListSyncWorkerTest {
  private val events = mockk<EventsManager>(relaxUnitFun = true)
  private val history = mockk<MdbListHistory>(relaxUnitFun = true)
  private val ratings = mockk<MdbListRatings>(relaxUnitFun = true)
  private val prompts = mockk<RatingPromptsRepository>(relaxUnitFun = true)
  private val collection = mockk<MdbListCollection>(relaxUnitFun = true)
  private val lists = mockk<MdbListLists>(relaxUnitFun = true)
  private val quickSync = mockk<QuickSyncRunner>()
  private val sync = MutableStateFlow<MdbListStatus.Sync?>(null)

  @Test
  fun `opening the app releases reminders after ratings and before the rest of the library`() =
    runBlocking {
      coEvery { quickSync.run() } returns QuickSyncRunner.Outcome(0, emptySet())
      foregroundSync().doWork()

      coVerifyOrder {
        history.sync(any(), any())
        ratings.sync()
        prompts.releaseImported()
        events.sendEvent(RatingRemindersChanged())
        collection.watchlist()
        lists.sync()
        events.sendEvent(MdbListSyncSuccess)
      }
    }

  @Test
  fun `a rejected rating keeps imported reminders on hold`() =
    runBlocking {
      coEvery { quickSync.run() } returns QuickSyncRunner.Outcome(0, setOf("ratings"))
      foregroundSync().doWork()

      coVerify { history.sync(any(), any()) }
      coVerify(exactly = 0) {
        prompts.releaseImported()
        events.sendEvent(RatingRemindersChanged())
      }
    }

  @Test
  fun `a first sync that fails is reported and no longer shown as running`() =
    runBlocking {
      coEvery { quickSync.run() } coAnswers {
        assertEquals(MdbListStatus.Sync(isUpload = false), sync.value)
        throw IOException()
      }
      foregroundSync().doWork()

      coVerifyOrder {
        events.sendEvent(MdbListSyncError)
        events.sendEvent(MdbListSyncResult(R.string.textMdbListSyncError, isError = true))
      }
      assertNull(sync.value)
    }

  private fun foregroundSync(): MdbListSyncWorker {
    val params = mockk<WorkerParameters>(relaxed = true)
    every { params.inputData } returns workDataOf("automatic" to true, "MDBLIST_FOREGROUND" to true)
    every { prompts.remindersEnabled } returns true
    return MdbListSyncWorker(
      context = mockk<Context>(relaxed = true, moreInterfaces = arrayOf(WidgetsProvider::class)),
      workerParams = params,
      account = mockk {
        every { syncLock } returns Mutex()
        coEvery { shouldCheck(true) } returns true
      },
      session = mockk {
        every { isAuthorized() } returns true
        every { isRateLimited } returns false
      },
      remote = mockk(relaxed = true),
      events = events,
      history = history,
      collection = collection,
      lists = lists,
      ratings = ratings,
      ratingPrompts = prompts,
      quickSync = quickSync,
      uploads = mockk(),
      syncStatus = mockk { every { sync } returns this@MdbListSyncWorkerTest.sync },
      preferences = mockk(relaxed = true),
    )
  }
}
