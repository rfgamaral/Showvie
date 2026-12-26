package com.michaldrabik.ui_progress_movies.main.cases

import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.ui_base.common.sheets.ratings.QuickRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.RatingType
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressMoviesMainCase @Inject constructor(
  private val moviesRepository: MoviesRepository,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val quickSyncManager: QuickSyncManager,
  private val quickRatings: QuickRatings,
) {

  suspend fun addToMyMovies(
    movie: Movie,
    customDate: ZonedDateTime?,
  ) = withContext(NonCancellable) {
    moviesRepository.myMovies.insert(movie.ids.tmdb, customDate)
    quickRatings.ask(RatingType.MOVIE, listOf(movie.ids.tmdb))
    onAdded(movie)
  }

  suspend fun addToMyMovies(movieId: IdTmdb): Boolean {
    val movie = moviesRepository.watchlistMovies.load(movieId) ?: return false
    moviesRepository.myMovies.insert(movieId, null)
    onAdded(movie)
    return true
  }

  private suspend fun onAdded(movie: Movie) {
    pinnedItemsRepository.removePinnedItem(movie)
    quickSyncManager.scheduleMovies(listOf(movie.tmdbId))
  }
}
