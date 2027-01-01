package com.michaldrabik.ui_base.common.shows

import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.mappers.EpisodeMapper
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.mappers.SeasonMapper
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.WatchlistAddition
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime

class ShowMembershipCaseTest {
  private val settings = mockk<SettingsRepository>()
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val transactions = mockk<TransactionsProvider>()
  private val shows = mockk<ShowsRepository>(relaxed = true)
  private val watchlist = shows.watchlistShows
  private val quickSync = mockk<QuickSyncManager>(relaxed = true)
  private val mappers = mockk<Mappers> {
    every { episode } returns EpisodeMapper()
    every { season } returns SeasonMapper(EpisodeMapper())
  }
  private val id = IdTmdb(42)
  private val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = id))
  private val membership = ShowMembershipCase(
    settings,
    quickSync,
    mockk(),
    mockk { every { IO } returns Dispatchers.Unconfined },
    local,
    mappers,
    transactions,
    shows,
    mockk(),
    mockk(relaxed = true),
  )

  init {
    coEvery { transactions.withTransaction<Boolean>(any()) } coAnswers { firstArg<suspend () -> Boolean>().invoke() }
  }

  @Test
  fun `only an unwatched show outside the Watchlist needs a decision`() =
    runBlocking {
      every { settings.watchlistAddition } returns WatchlistAddition.ASK
      assertEquals(WatchlistAddition.ASK, membership.watchlistAddition(show))
      coEvery { local.episodes.getWatchedCount(id.id) } returns 1
      assertEquals(WatchlistAddition.NO, membership.watchlistAddition(show))
      coEvery { local.episodes.getWatchedCount(id.id) } returns 0
      coEvery { watchlist.exists(id) } returns true
      assertEquals(WatchlistAddition.NO, membership.watchlistAddition(show))
    }

  @Test
  fun `adding to both saves and syncs the Watchlist entry only once`() =
    runBlocking {
      coEvery { watchlist.exists(id) } returnsMany listOf(false, true)

      membership.addToMyShows(show, emptyList(), includeWatchlist = true)
      membership.addToMyShows(show, emptyList(), includeWatchlist = true)

      coVerify(exactly = 1) { watchlist.insert(id, any()) }
      coVerify(exactly = 1) { quickSync.scheduleShowsWatchlist(listOf(id.id)) }
    }

  @Test
  fun `storing seasons updates saved episodes and keeps what was watched`() =
    runBlocking {
      val watchedAt = ZonedDateTime.parse("2026-12-01T20:00:00Z")
      val aired = ZonedDateTime.parse("2026-12-20T20:00:00Z")
      val watched = Episode.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)), number = 1, firstAired = watchedAt)
      val undated = Episode.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(2)), number = 2)
      val season = Season.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(10)), number = 1)
      val savedWatched = mappers.episode.toDatabase(watched, season, id, true, watchedAt)
      val savedUndated = mappers.episode.toDatabase(undated, season, id, false, null)
      coEvery { local.episodes.getAllByShowId(id.id) } returns listOf(savedWatched, savedUndated)
      coEvery { local.episodes.getAllWatchedForShows(listOf(id.id)) } returns listOf(savedWatched)
      coEvery { local.seasons.getAllByShowId(id.id) } returns
        listOf(mappers.season.toDatabase(season.copy(episodeCount = 1), id, true))
      val current = season.copy(episodeCount = 2, episodes = listOf(watched, undated.copy(firstAired = aired)))
      val expectedSeason = mappers.season.toDatabase(current, id, false)

      membership.storeSeasons(show, listOf(current))

      coVerify { local.seasons.upsert(listOf(expectedSeason)) }
      coVerify { local.episodes.upsert(listOf(savedWatched, savedUndated.copy(firstAired = aired))) }
    }

  @Test
  fun `a season missing unwatched episodes isn't stored as watched`() =
    runBlocking {
      val watched = Episode.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)), number = 1)
      val season = Season.EMPTY.copy(
        ids = Ids.EMPTY.copy(tmdb = IdTmdb(10)),
        number = 1,
        episodeCount = 2,
        episodes = listOf(watched),
      )
      val saved = mappers.episode.toDatabase(watched, season, id, true, null)
      coEvery { local.episodes.getAllWatchedForShows(listOf(id.id)) } returns listOf(saved)
      val expectedSeason = mappers.season.toDatabase(season, id, false)

      membership.storeSeasons(show, listOf(season))

      coVerify { local.seasons.upsert(listOf(expectedSeason)) }
    }
}
