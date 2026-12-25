package com.michaldrabik.ui_base.common.shows

import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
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

class ShowMembershipCaseTest {
  private val settings = mockk<SettingsRepository>()
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val transactions = mockk<TransactionsProvider>()
  private val shows = mockk<ShowsRepository>(relaxed = true)
  private val watchlist = shows.watchlistShows
  private val quickSync = mockk<QuickSyncManager>(relaxed = true)
  private val id = IdTmdb(42)
  private val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = id))
  private val membership = ShowMembershipCase(
    settings,
    quickSync,
    mockk(),
    mockk { every { IO } returns Dispatchers.Unconfined },
    local,
    mockk(),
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
}
