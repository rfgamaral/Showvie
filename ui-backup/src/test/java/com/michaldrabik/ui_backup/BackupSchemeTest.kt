package com.michaldrabik.ui_backup

import com.michaldrabik.ui_backup.features.export.cases.CreateBackupJsonUseCase
import com.michaldrabik.ui_backup.features.export.cases.CreateBackupSchemeFromJsonUseCase
import com.michaldrabik.ui_backup.features.export.workers.BackupExportWorker
import com.michaldrabik.ui_backup.model.BackupEpisode
import com.michaldrabik.ui_backup.model.BackupList
import com.michaldrabik.ui_backup.model.BackupListItem
import com.michaldrabik.ui_backup.model.BackupLists
import com.michaldrabik.ui_backup.model.BackupMovie
import com.michaldrabik.ui_backup.model.BackupMovies
import com.michaldrabik.ui_backup.model.BackupScheme
import com.michaldrabik.ui_backup.model.BackupSeasonRating
import com.michaldrabik.ui_backup.model.BackupShow
import com.michaldrabik.ui_backup.model.BackupShows
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSchemeTest {
  private val parse = CreateBackupSchemeFromJsonUseCase()
  private val date = "2026-03-01T04:05:06Z"

  @Test
  fun `version one preserves typed IDs progress precision and linked list order`() =
    runBlocking {
      val movie = BackupListItem(55, "movie", 1, date, date, date)
      val show = movie.copy(type = "show", rank = 2)
      val list = BackupList(103, "list", "List", null, "private", 2, date, date, listOf(movie, show))
      val scheme = BackupScheme(
        version = BackupConfig.SCHEME_VERSION,
        platform = BackupConfig.SCHEME_PLATFORM,
        createdAt = date,
        shows = BackupShows(
          collectionHistory = listOf(BackupShow(55, "Show", date, date)),
          progressEpisodes = listOf(BackupEpisode(12, 55, 3, 1, date)),
          progressFirstWatches = mapOf(56L to date),
          progressOnHold = listOf(55),
          ratingsSeasons = listOf(BackupSeasonRating(13, 55, 1, 8.5F, date)),
        ),
        movies = BackupMovies(collectionWatchlist = listOf(BackupMovie(55, "Movie", date))),
        lists = BackupLists(listOf(list)),
      )
      val worker = object : BackupExportWorker {
        override suspend fun run() = scheme
      }
      val json = CreateBackupJsonUseCase(worker)()
      assertTrue(json.contains(""""version":1"""))
      assertTrue(json.contains(""""tmId":12,"stmId":55"""))
      assertTrue(json.contains(""""mdbId":103"""))
      assertTrue(json.contains(""""pF":{"56":"$date"}"""))
      assertEquals(scheme, parse(json).getOrThrow())
      assertTrue(parse(json.replace("\"ic\":2", "\"ic\":1")).isFailure)
      assertTrue(parse(json.replace("\"movie\"", "\"show\"")).isFailure)
    }

  @Test
  fun `invalid files and unsupported versions are rejected before restore`() {
    assertTrue(parse("null").isFailure)
    assertTrue(parse("""{"version":2,"platform":"android","createdAt":"$date"}""").isFailure)
    assertTrue(parse("""{"version":1,"platform":"android","createdAt":"$date","shows":{"cH":[{}]}}""").isFailure)
  }
}
