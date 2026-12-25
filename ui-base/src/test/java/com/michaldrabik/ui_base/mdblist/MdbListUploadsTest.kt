package com.michaldrabik.ui_base.mdblist

import android.content.SharedPreferences
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.database.model.Movie
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncRunner
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

class MdbListUploadsTest {
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val runner = mockk<QuickSyncRunner>(relaxUnitFun = true)
  private val preferences = mockk<SharedPreferences>()
  private val lists = mockk<MdbListLists>()
  private val account = mockk<MdbListAccount>()
  private val uploads = MdbListUploads(local, mockk(relaxed = true), lists, runner, account, preferences)

  init {
    every { account.syncLock } returns Mutex()
    every { preferences.getLong(MdbListSyncWorker.LAST_FULL_IMPORT, 0) } returns 1
    every { preferences.getString(MdbListUploads.CONNECTION, null) } returns "first"
    coEvery { lists.pending() } returns emptyList()
  }

  private fun movie(
    id: Long,
    date: Long,
  ) = mockk<Movie> {
    every { idTmdb } returns id
    every { updatedAt } returns date
    every { createdAt } returns date
  }

  @Test
  fun `the first review waits for a successful import and cannot upload by itself`() =
    runBlocking {
      val editor = mockk<SharedPreferences.Editor>(relaxed = true)
      var offer = true
      every { preferences.edit() } returns editor
      every { preferences.getBoolean(MdbListUploads.INITIAL_REVIEW, false) } answers { offer }
      every { editor.remove(MdbListUploads.INITIAL_REVIEW) } answers {
        offer = false
        editor
      }
      every { preferences.getLong(MdbListSyncWorker.LAST_FULL_IMPORT, 0) } returnsMany listOf(0L, 1L, 1L)
      coEvery { local.myMovies.getAll() } returns listOf(movie(42, 5000))
      assertNull(uploads.firstReview())
      assertEquals(1, uploads.firstReview()?.movies)
      assertNull(uploads.firstReview())
      assertEquals(1, uploads.review()?.movies)
      coVerify(exactly = 0) { runner.uploadExisting(any()) }
    }

  @Test
  fun `a season rating without a parent stays local without blocking the rest of the review`() =
    runBlocking {
      val now = ZonedDateTime.now()
      val rating = Rating(7, "season", 9F, 2, null, now, now, now)
      coEvery { local.ratings.getAllByType("season") } returns listOf(rating)
      coEvery { local.seasons.getById(7) } returns null
      coEvery { local.myMovies.getAll() } returns listOf(movie(42, 5000))

      val review = requireNotNull(uploads.review())
      assertEquals(1, review.movies)
      assertEquals(0, review.ratings)
    }

  @Test
  fun `confirmed account data never prompts for an upload`() =
    runBlocking {
      val key = "watched:movie"
      coEvery { local.myMovies.getAll() } returns listOf(movie(42, 5999))
      coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 42, 5000))
      assertNull(uploads.review())
    }

  @Test
  fun `a different title or connection requires another review even when the totals match`() =
    runBlocking {
      coEvery { local.watchlistMovies.getAll() } returns listOf(movie(42, 5000))
      val review = requireNotNull(uploads.review())
      assertEquals(1, review.watchlist)
      coEvery { local.watchlistMovies.getAll() } returns listOf(movie(43, 5000))
      assertFalse(uploads.upload(review.confirmation))
      coEvery { local.watchlistMovies.getAll() } returns listOf(movie(42, 5000))
      every { preferences.getString(MdbListUploads.CONNECTION, null) } returns "second"
      assertFalse(uploads.upload(review.confirmation))
      coVerify(exactly = 0) { runner.uploadExisting(any()) }
    }

  @Test
  fun `a confirmed upload sends only missing and newer watches`() =
    runBlocking {
      val key = "watched:movie"
      val watches = listOf(movie(1, 2000), movie(2, 3000), movie(3, 4000))
      coEvery { local.myMovies.getAll() } returns watches
      val saved = listOf(MdbListSyncLog(key, 1, 2000), MdbListSyncLog(key, 2, 1000))
      coEvery { local.mdbListSyncLog.get(key) } returns saved
      val review = requireNotNull(uploads.review())
      assertEquals(2, review.movies)
      assertTrue(uploads.upload(review.confirmation))
      coVerify(exactly = 1) {
        runner.uploadExisting(
          match { batch -> batch.map { it.idTmdb } == listOf(2L, 3L) && batch.all { it.type == Type.MOVIE } },
        )
      }
    }
}
