package com.michaldrabik.repository.movies.ratings

import com.michaldrabik.common.ConfigVariant
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.Ratings
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MoviesExternalRatingsRepository @Inject constructor(
  private val remoteSource: MdbListApi,
  private val session: MdbListSession,
  private val localSource: LocalDataSource,
  private val mappers: Mappers,
) {

  suspend fun loadRatings(movie: Movie): Ratings {
    if (!session.isAuthorized()) return Ratings()
    val localRatings = localSource.movieRatings.getById(movie.tmdbId)
    localRatings?.let {
      if (nowUtcMillis() - it.updatedAt < ConfigVariant.RATINGS_CACHE_DURATION) {
        return mappers.ratings.fromDatabase(it)
      }
    }

    val remoteRatings = mappers.ratings.fromNetwork(remoteSource.media("movie", movie.tmdbId))

    val dbRatings = mappers.ratings.toMovieDatabase(movie.ids.tmdb, remoteRatings)
    localSource.movieRatings.upsert(dbRatings)

    return remoteRatings
  }
}
