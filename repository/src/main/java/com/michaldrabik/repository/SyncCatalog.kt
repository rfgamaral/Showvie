package com.michaldrabik.repository

import com.michaldrabik.common.Mode
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_remote.tmdb.TmdbRemoteDataSource
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.movies.MovieDetailsRepository
import com.michaldrabik.repository.shows.ShowDetailsRepository
import com.michaldrabik.ui_model.IdTmdb
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException
import javax.inject.Inject

class SyncCatalog @Inject constructor(
  private val local: LocalDataSource,
  private val episodes: EpisodesManager,
  private val tmdb: TmdbRemoteDataSource,
  private val mappers: Mappers,
  private val shows: ShowDetailsRepository,
  private val movies: MovieDetailsRepository,
) {
  suspend fun ensureEpisodes(
    id: Long,
    expected: Set<Long> = emptySet(),
    skipUnavailable: Boolean = false,
  ): Boolean {
    val existing = local.episodes.getAllByShowId(id)
    val cached = existing.map { it.idTmdb }.toSet()
    if (existing.any { !it.isWatched } && cached.containsAll(expected)) return true
    if (expected.isNotEmpty() && cached.containsAll(expected) && local.myShows.checkExists(id)) return true
    return load(skipUnavailable) {
      val show = shows.load(IdTmdb(id))
      val seasons = tmdb.fetchSeasons(id).map(mappers.season::fromNetwork)
      episodes.invalidateSeasons(show, seasons)
    }
  }

  suspend fun ensure(
    type: Mode,
    ids: Collection<Long>,
    skipUnavailable: Boolean = false,
  ) = coroutineScope {
    val unavailable = mutableSetOf<Long>()
    ids.distinct().chunked(4).forEach { batch ->
      batch
        .map { id ->
          async {
            require(id > 0)
            val available = load(skipUnavailable) {
              when (type) {
                Mode.SHOWS -> if (local.shows.getById(id) == null) shows.load(IdTmdb(id))
                Mode.MOVIES -> if (local.movies.getById(id) == null) movies.load(IdTmdb(id))
              }
            }
            id.takeUnless { available }
          }
        }.awaitAll()
        .filterNotNullTo(unavailable)
    }
    unavailable
  }

  private suspend fun load(
    skipUnavailable: Boolean,
    fetch: suspend () -> Unit,
  ): Boolean =
    try {
      fetch()
      true
    } catch (error: HttpException) {
      if (!skipUnavailable || error.code() != 404) throw error
      false
    }
}
