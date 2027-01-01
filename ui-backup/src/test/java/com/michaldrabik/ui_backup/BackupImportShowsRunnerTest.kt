package com.michaldrabik.ui_backup

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.FIRST_SHOW_WATCH
import com.michaldrabik.ui_backup.features.import_.runners.BackupImportShowsRunner
import com.michaldrabik.ui_backup.model.BackupEpisode
import com.michaldrabik.ui_backup.model.BackupShow
import com.michaldrabik.ui_backup.model.BackupShows
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test

class BackupImportShowsRunnerTest {
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val date = "2026-03-01T04:05:06Z"
  private val firstDate = "2019-01-02T03:04:05Z"
  private val first = requireNotNull(firstDate.toUtcDateTime()).toMillis()
  private val backup = BackupShows(
    collectionHistory = listOf(BackupShow(55, "Show", date, date, firstDate)),
    progressEpisodes = listOf(BackupEpisode(12, 55, 3, 1, null)),
  )
  private val runner = BackupImportShowsRunner(
    dispatchers = mockk<CoroutineDispatchers> { every { IO } returns Dispatchers.Unconfined },
    localSource = local,
    catalog = mockk(relaxed = true),
    showsRepository = mockk(relaxed = true),
    pinnedItemsRepository = mockk(relaxed = true),
    onHoldItemsRepository = mockk(relaxed = true),
    ratingsRepository = mockk(relaxed = true),
    episodesManager = mockk(relaxed = true),
  )

  @Test
  fun `restoring episodes without dates keeps the first watch`() =
    runBlocking {
      coEvery { local.episodes.getFirstWatchTime(55) } returns null

      runner.run(backup)

      coVerify { local.mdbListSyncLog.record(listOf(MdbListSyncLog(FIRST_SHOW_WATCH, 55, first))) }
    }

  @Test
  fun `restoring a rewatched show brings back its first watch`() =
    runBlocking {
      coEvery { local.episodes.getFirstWatchTime(55) } returns first + 1

      runner.run(backup)

      coVerify { local.mdbListSyncLog.record(listOf(MdbListSyncLog(FIRST_SHOW_WATCH, 55, first))) }
    }

  @Test
  fun `restoring keeps an earlier first watch already on the device`() =
    runBlocking {
      coEvery { local.episodes.getFirstWatchTime(55) } returns first - 1

      runner.run(backup)

      coVerify(exactly = 0) { local.mdbListSyncLog.record(any()) }
    }
}
