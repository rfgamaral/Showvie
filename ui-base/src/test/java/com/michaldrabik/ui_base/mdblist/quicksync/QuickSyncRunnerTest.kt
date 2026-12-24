package com.michaldrabik.ui_base.mdblist.quicksync

import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.RejectedItemsException
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.repository.mappers.UserRatingsMapper
import com.michaldrabik.ui_base.mdblist.MdbListCollection
import com.michaldrabik.ui_base.mdblist.MdbListRatings
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.time.ZonedDateTime

class QuickSyncRunnerTest {
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val queue = local.mdbListSyncQueue
  private val log = local.mdbListSyncLog
  private val remote = mockk<MdbListApi>(relaxUnitFun = true)
  private val collection = mockk<MdbListCollection>()
  private val ratings = MdbListRatings(local, remote, UserRatingsMapper(), mockk())
  private val runner = QuickSyncRunner(remote, local, mockk(), collection, ratings)
  private val episode = MdbListSyncQueue(1, 42, type = Type.EPISODE, watchedAt = 1234)

  @Test
  fun `a queued rating never turns into a watch or removes the whole show`() =
    runBlocking {
      val date = ZonedDateTime.parse("2026-03-15T10:00:00Z")
      val movie = Rating(42, "movie", 8.5F, null, null, date, date, date)
      val season = movie.copy(type = "season", rating = 0F, seasonNumber = 2, idShowTmdb = 77)
      val save = MdbListSyncQueue(idTmdb = 42, type = Type.RATE_MOVIE, rating = movie)
      val remove = save.copy(type = Type.RATE_SEASON, remove = true, rating = season)
      coEvery { queue.getAll() } returns listOf(save, remove)

      assertEquals(2, runner.run().uploaded)

      coVerify { remote.postRatings(match { it.movies.single().rating == 8.5F && it.shows.isEmpty() }) }
      coVerify {
        remote.deleteRatings(
          match {
            val change = it.shows.single()
            change.ids.tmdb == 77L && change.seasons?.single()?.number == 2
          },
        )
      }
      coVerify { log.forget("ratings:season", listOf(42L)) }
      coVerify(exactly = 0) { remote.postSyncWatched(any()) }
    }

  @Test
  fun `a watch keeps its exact saved date until the next import`() =
    runBlocking {
      coEvery { queue.getAll() } returns listOf(episode)
      assertEquals(QuickSyncRunner.Outcome(1, emptySet()), runner.run())
      val request = SyncRequest(episodes = listOf(SyncRequest.Change(TmdbId(42), "1970-01-01T00:00:01.234Z")))
      coVerify {
        remote.postSyncWatched(request)
        log.record(listOf(MdbListSyncLog("watched:episode", 42, 1234)))
        queue.delete(listOf(episode))
      }
    }

  @Test
  fun `rejection retains the failed batch and lets independent categories finish`() =
    runBlocking {
      val movie = MdbListSyncQueue(2, 42, type = Type.MOVIE_WATCHLIST)
      coEvery { queue.getAll() } returns listOf(episode, movie)
      coEvery { remote.postSyncWatched(any()) } throws RejectedItemsException()
      assertEquals(QuickSyncRunner.Outcome(1, setOf("history")), runner.run())
      coVerify(exactly = 0) { queue.delete(listOf(episode)) }
      coVerify {
        queue.delete(listOf(movie))
        log.record(listOf(MdbListSyncLog("watchlist:movie", 42, 0)))
      }
    }

  @Test
  fun `an offline write is never acknowledged`() {
    coEvery { queue.getAll() } returns listOf(episode)
    coEvery { remote.postSyncWatched(any()) } throws IOException()
    assertThrows(IOException::class.java) { runBlocking { runner.run() } }
    coVerify(exactly = 0) {
      queue.delete(any())
      log.record(any())
    }
  }

  @Test
  fun `a status unsupported without history stays local and does not retry forever`() =
    runBlocking {
      val held = MdbListSyncQueue(2, 22, type = Type.DROPPED, onHold = true)
      coEvery { queue.getAll() } returns listOf(held)
      coEvery { collection.changeStatus(listOf(22L), true) } returns 0
      assertEquals(QuickSyncRunner.Outcome(0, emptySet()), runner.run())
      coVerify { queue.delete(listOf(held)) }
    }
}
