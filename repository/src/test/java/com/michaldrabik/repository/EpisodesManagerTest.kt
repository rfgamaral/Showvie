package com.michaldrabik.repository

import com.michaldrabik.data_local.sources.EpisodesLocalDataSource
import com.michaldrabik.repository.common.BaseMockTest
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.EpisodeBundle
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.Show
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test

class EpisodesManagerTest : BaseMockTest() {
  private val shows = mockk<ShowsRepository>(relaxed = true)
  private val episodes = mockk<EpisodesLocalDataSource>(relaxed = true)
  private val id = IdTmdb(42)
  private val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = id))
  private val bundle = EpisodeBundle(Episode.EMPTY, Season.EMPTY, show)

  private fun manager() = EpisodesManager(shows, episodes, mockk(relaxed = true), mockk(), transactions, mappers)

  @Test
  fun `watching a saved show starts tracking it`() {
    runBlocking {
      val tracked = shows.myShows
      val watchlist = shows.watchlistShows
      coEvery { watchlist.exists(id) } returns true
      coEvery { episodes.getLatestWatchTime(id.id) } returns 123L

      manager().setEpisodeWatched(bundle, null)

      coVerify { watchlist.delete(id) }
      coVerify { tracked.insert(id, 123L) }
    }
  }

  @Test
  fun `watching a show on no list starts tracking it`() {
    runBlocking {
      val tracked = shows.myShows
      coEvery { episodes.getLatestWatchTime(id.id) } returns 123L

      manager().setEpisodeWatched(bundle, null)

      coVerify { tracked.insert(id, 123L) }
    }
  }

  @Test
  fun `watching a hidden show keeps it out of My Shows`() {
    runBlocking {
      val tracked = shows.myShows
      val hidden = shows.hiddenShows
      coEvery { hidden.exists(id) } returns true

      manager().setEpisodeWatched(bundle, null)

      coVerify(exactly = 0) { tracked.insert(any(), any()) }
    }
  }

  @Test
  fun `watching a show on both lists keeps its original My Shows entry`() {
    runBlocking {
      val tracked = shows.myShows
      val watchlist = shows.watchlistShows
      coEvery { watchlist.exists(id) } returns true
      coEvery { tracked.exists(id) } returns true
      coEvery { episodes.getLatestWatchTime(id.id) } returns 123L

      manager().setEpisodeWatched(bundle, null)

      coVerify { watchlist.delete(id) }
      coVerify { tracked.updateWatchedAt(id.id, 123L) }
      coVerify(exactly = 0) { tracked.insert(any(), any()) }
    }
  }
}
