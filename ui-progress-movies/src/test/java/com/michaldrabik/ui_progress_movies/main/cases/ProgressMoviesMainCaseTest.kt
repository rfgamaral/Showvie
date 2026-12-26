package com.michaldrabik.ui_progress_movies.main.cases

import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.ui_base.common.sheets.ratings.QuickRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_progress_movies.BaseMockTest
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

@Suppress("EXPERIMENTAL_API_USAGE")
class ProgressMoviesMainCaseTest : BaseMockTest() {

  @RelaxedMockK lateinit var moviesRepository: MoviesRepository
  @RelaxedMockK lateinit var pinnedItemsRepository: PinnedItemsRepository
  @RelaxedMockK lateinit var quickSyncManager: QuickSyncManager
  @RelaxedMockK lateinit var quickRatings: QuickRatings

  private lateinit var SUT: ProgressMoviesMainCase

  @Before
  override fun setUp() {
    super.setUp()
    SUT = ProgressMoviesMainCase(
      moviesRepository,
      pinnedItemsRepository,
      quickSyncManager,
      quickRatings,
    )
  }

  @After
  fun tearDown() {
    clearAllMocks()
  }

  @Test
  fun `Should add movie to movies history properly`() =
    runTest {
      val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(123)))

      SUT.addToMyMovies(movie, null)

      coVerify { moviesRepository.myMovies.insert(IdTmdb(123), null) }
      coVerify { pinnedItemsRepository.removePinnedItem(movie) }
      coVerify { quickSyncManager.scheduleMovies(listOf(123)) }
      verify { quickRatings.ask(RatingType.MOVIE, listOf(IdTmdb(123))) }
    }

  @Test
  fun `Should queue the upload when the screen closes during the save`() =
    runTest {
      val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(123)))
      val saved = CompletableDeferred<Unit>()
      coEvery { moviesRepository.myMovies.insert(any(), any()) } coAnswers { saved.await() }

      val job = launch { SUT.addToMyMovies(movie, null) }
      runCurrent()
      job.cancel()
      saved.complete(Unit)
      job.join()

      coVerify { quickSyncManager.scheduleMovies(listOf(123)) }
      verify { quickRatings.ask(RatingType.MOVIE, listOf(IdTmdb(123))) }
    }

  @Test
  fun `Should add movie to movies history properly using only ID`() =
    runTest {
      val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(123)))
      coEvery { moviesRepository.watchlistMovies.load(movie.ids.tmdb) } returns movie

      SUT.addToMyMovies(movie.ids.tmdb)

      coVerify { moviesRepository.myMovies.insert(IdTmdb(123), null) }
      coVerify { pinnedItemsRepository.removePinnedItem(movie) }
      coVerify { quickSyncManager.scheduleMovies(listOf(123)) }
      verify(exactly = 0) { quickRatings.ask(any(), any()) }
    }

  @Test
  fun `ignore a stale widget action after a movie leaves the watchlist`() =
    runTest {
      coEvery { moviesRepository.watchlistMovies.load(IdTmdb(123)) } returns null

      SUT.addToMyMovies(IdTmdb(123))

      coVerify(exactly = 0) { moviesRepository.myMovies.insert(any(), any()) }
      coVerify(exactly = 0) { quickSyncManager.scheduleMovies(any()) }
    }
}
