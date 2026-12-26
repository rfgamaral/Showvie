package com.michaldrabik.repository.movies

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.MOVIE_PLAYS
import com.michaldrabik.data_local.database.model.MyMovie
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Movie
import java.time.ZonedDateTime
import javax.inject.Inject

class MyMoviesRepository @Inject constructor(
  private val localSource: LocalDataSource,
  private val transactions: TransactionsProvider,
  private val mappers: Mappers,
) {

  suspend fun load(id: IdTmdb) =
    localSource.myMovies.getById(id.id)?.let {
      mappers.movie.fromDatabase(it)
    }

  data class Play(
    val watchedAt: Long,
    val id: Long? = null,
  )

  suspend fun watchHistory(movie: Movie): List<Play> {
    val plays = localSource.mdbListSyncLog
      .get(MOVIE_PLAYS + movie.ids.tmdb.id)
      .map { Play(it.version, it.id) }
      .sortedByDescending { it.watchedAt }
    if (plays.firstOrNull()?.watchedAt != movie.updatedAt || plays.last().watchedAt < movie.createdAt) {
      return listOf(Play(movie.createdAt))
    }
    return if (plays.last().watchedAt == movie.createdAt) plays else plays + Play(movie.createdAt)
  }

  suspend fun loadAll() =
    localSource.myMovies
      .getAll()
      .map { mappers.movie.fromDatabase(it) }

  suspend fun loadAll(ids: List<IdTmdb>) =
    localSource.myMovies
      .getAll(ids.map { it.id })
      .map { mappers.movie.fromDatabase(it) }

  suspend fun loadAllRecent(amount: Int) =
    localSource.myMovies
      .getAllRecent(amount)
      .map { mappers.movie.fromDatabase(it) }

  suspend fun loadAllIds() = localSource.myMovies.getAllTmdbIds()

  suspend fun insert(
    id: IdTmdb,
    customDate: ZonedDateTime?,
    addedAt: Long? = null,
  ) {
    val watchedAt = customDate?.toMillis() ?: nowUtcMillis()
    val movie = MyMovie.fromTmdbId(id.id, watchedAt, addedAt ?: watchedAt)
    transactions.withTransaction {
      with(localSource) {
        myMovies.insert(listOf(movie))
        watchlistMovies.deleteById(id.id)
        archiveMovies.deleteById(id.id)
      }
    }
  }

  suspend fun delete(id: IdTmdb) = localSource.myMovies.deleteById(id.id)

  suspend fun exists(id: IdTmdb) = localSource.myMovies.checkExists(id.id)
}
