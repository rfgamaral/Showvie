package com.michaldrabik.ui_profile.cases

import com.michaldrabik.common.Mode.MOVIES
import com.michaldrabik.common.Mode.SHOWS
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.repository.images.MovieImagesProvider
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageStatus.AVAILABLE
import com.michaldrabik.ui_model.ImageStatus.UNKNOWN
import com.michaldrabik.ui_model.ImageType.FANART
import com.michaldrabik.ui_model.Show
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

class ProfileBackdropCase @Inject constructor(
  dispatchers: CoroutineDispatchers,
  private val settingsRepository: SettingsRepository,
  private val showsRepository: ShowsRepository,
  private val moviesRepository: MoviesRepository,
  private val localSource: LocalDataSource,
  private val showImages: ShowImagesProvider,
  private val movieImages: MovieImagesProvider,
) {

  val backdrop = flow {
    val tabs = settingsRepository.trackingMode.tabs
    val shows = if (SHOWS in tabs) loadShows() else emptyMap()
    val episode = localSource.episodes
      .getAllWatched()
      .filter { it.idShowTmdb in shows }
      .maxByOrNull { it.lastWatchedAt?.toMillis() ?: 0 }
    val movie = if (MOVIES in tabs) moviesRepository.myMovies.loadAll().maxByOrNull { it.updatedAt } else null
    val show = episode
      ?.takeIf { (it.lastWatchedAt?.toMillis() ?: 0) >= (movie?.updatedAt ?: 0) }
      ?.let { shows[it.idShowTmdb] }

    val cached = show?.let { showImages.findCachedImage(it, FANART) }
      ?: movie?.let { movieImages.findCachedImage(it, FANART) }
    emit(cached?.url)

    if (cached?.status == UNKNOWN) {
      try {
        val remote = show?.let { showImages.loadRemoteImage(it, FANART) }
          ?: movie?.let { movieImages.loadRemoteImage(it, FANART) }
        emit(remote?.url)
      } catch (error: Exception) {
        rethrowCancellation(error)
      }
    }
  }.flowOn(dispatchers.IO)

  private suspend fun loadShows(): Map<Long, Show> {
    val shows = with(showsRepository) { myShows.loadAll() + watchlistShows.loadAll() + hiddenShows.loadAll() }
    return shows.associateBy { it.tmdbId }
  }

  private val Image.url get() = fullFileUrl.takeIf { status == AVAILABLE }
}
