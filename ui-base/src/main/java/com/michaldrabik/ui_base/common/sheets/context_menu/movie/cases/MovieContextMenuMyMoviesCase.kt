package com.michaldrabik.ui_base.common.sheets.context_menu.movie.cases

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.ui_base.common.sheets.context_menu.events.RemoveMdbListUiEvent
import com.michaldrabik.ui_base.common.sheets.ratings.QuickRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_base.notifications.AnnouncementManager
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.RatingType
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject

@ViewModelScoped
class MovieContextMenuMyMoviesCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val moviesRepository: MoviesRepository,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val announcementManager: AnnouncementManager,
  private val quickSyncManager: QuickSyncManager,
  private val quickRatings: QuickRatings,
) {

  suspend fun moveToMyMovies(
    tmdbId: IdTmdb,
    customDate: ZonedDateTime? = null,
  ) = withContext(dispatchers.IO + NonCancellable) {
    val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdbId))

    val isWatchlist = moviesRepository.watchlistMovies.exists(tmdbId)

    moviesRepository.myMovies.insert(tmdbId, customDate)
    quickRatings.ask(RatingType.MOVIE, listOf(tmdbId))
    pinnedItemsRepository.removePinnedItem(movie)
    announcementManager.refreshMoviesAnnouncements()
    with(quickSyncManager) {
      clearWatchlistMovies(listOf(tmdbId.id))
      scheduleMovies(listOf(tmdbId.id))
    }

    RemoveMdbListUiEvent(removeWatchlist = isWatchlist)
  }

  suspend fun removeFromMyMovies(tmdbId: IdTmdb) =
    withContext(dispatchers.IO) {
      val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdbId))
      moviesRepository.myMovies.delete(tmdbId)
      pinnedItemsRepository.removePinnedItem(movie)
      quickSyncManager.clearMovies(listOf(tmdbId.id))
    }
}
