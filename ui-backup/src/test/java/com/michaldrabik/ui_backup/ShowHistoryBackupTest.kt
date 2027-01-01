package com.michaldrabik.ui_backup

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.FIRST_SHOW_WATCH
import com.michaldrabik.data_local.sources.MyShowsLocalDataSource
import com.michaldrabik.ui_backup.features.export.cases.CreateBackupJsonUseCase
import com.michaldrabik.ui_backup.features.export.cases.CreateBackupSchemeFromJsonUseCase
import com.michaldrabik.ui_backup.features.export.runners.BackupExportShowsRunner
import com.michaldrabik.ui_backup.features.export.workers.BackupExportWorker
import com.michaldrabik.ui_backup.features.import_.runners.BackupImportShowsRunner
import com.michaldrabik.ui_backup.model.BackupScheme
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ShowHistoryBackupTest {
  private val dispatchers = mockk<CoroutineDispatchers> { every { IO } returns Dispatchers.Unconfined }
  private val source = mockk<LocalDataSource>(relaxed = true)
  private val target = mockk<LocalDataSource>(relaxed = true)
  private val date = "2026-03-01T04:05:06Z"
  private val latest = requireNotNull(date.toUtcDateTime())
  private val firstDate = "2019-01-02T03:04:05.678Z"
  private val first = MdbListSyncLog(FIRST_SHOW_WATCH, 55, requireNotNull(firstDate.toUtcDateTime()).toMillis())

  @Test
  fun `a removed show keeps its first watch only while it has watched episodes`() =
    runBlocking {
      val episode = Episode(12, 1, 55, 1, 3, null, "", "", null, 0F, 0, 0, true, latest)
      val tracked = MyShowsLocalDataSource.Entry(57, "Tracked", 0, null, null)
      coEvery { source.myShows.getForBackup() } returns listOf(tracked)
      coEvery { source.episodes.getAllWatched() } returns listOf(episode, episode.copy(idTmdb = 13, idShowTmdb = 57))
      coEvery { source.mdbListSyncLog.get(FIRST_SHOW_WATCH) } returns
        listOf(first, first.copy(id = 56), first.copy(id = 57))

      assertEquals(mapOf(55L to firstDate), export().shows.progressFirstWatches)
    }

  @Test
  fun `restoring a removed show brings back its first watch without adding it to My Shows`() =
    runBlocking {
      val backup = CreateBackupSchemeFromJsonUseCase()(
        """
        {"version":1,"platform":"android","createdAt":"$date","shows":{
          "pEp":[{"tmId":12,"stmId":55,"sN":1,"eN":3,"a":"$date"}],
          "pF":{"55":"$firstDate"}
        }}
        """,
      ).getOrThrow()
      coEvery { target.episodes.getFirstWatchTime(55) } returns latest.toMillis()

      BackupImportShowsRunner(
        dispatchers = dispatchers,
        localSource = target,
        catalog = mockk(relaxed = true),
        showsRepository = mockk(relaxed = true),
        pinnedItemsRepository = mockk(relaxed = true),
        onHoldItemsRepository = mockk(relaxed = true),
        ratingsRepository = mockk(relaxed = true),
        episodesManager = mockk(relaxed = true),
      ).run(backup.shows)

      coVerify(exactly = 0) { target.myShows.insert(any()) }
      coVerify(exactly = 1) { target.mdbListSyncLog.record(listOf(first)) }
    }

  private suspend fun export(): BackupScheme {
    val exporter = BackupExportShowsRunner(
      dispatchers = dispatchers,
      localSource = source,
      pinnedItemsRepository = mockk(relaxed = true),
      onHoldItemsRepository = mockk(relaxed = true),
      ratingsRepository = mockk(relaxed = true),
    )
    val worker = object : BackupExportWorker {
      override suspend fun run() = BackupScheme(1, "android", date, shows = exporter.run())
    }
    return CreateBackupSchemeFromJsonUseCase()(CreateBackupJsonUseCase(worker)()).getOrThrow()
  }
}
