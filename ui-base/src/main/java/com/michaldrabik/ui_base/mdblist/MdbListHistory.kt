package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.dateFromMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.FIRST_SHOW_WATCH
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.MOVIE_PLAYS
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.WatchedItem
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.movies.MyMoviesRepository.Play
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingType
import java.time.ZonedDateTime
import javax.inject.Inject

class MdbListHistory @Inject constructor(
  private val local: LocalDataSource,
  private val remote: MdbListApi,
  private val catalog: SyncCatalog,
  private val episodesManager: EpisodesManager,
  private val movies: MoviesRepository,
  private val transactions: TransactionsProvider,
  private val ratingPrompts: RatingPromptsRepository,
) {
  suspend fun sync(
    refreshDates: Boolean = false,
    firstImport: Boolean = false,
  ) {
    val snapshot = remote.fetchWatched()
    val movieDates = dates(snapshot.movies)
    val episodeDates = dates(snapshot.episodes)
    importMovies(movieDates, refreshDates, firstImport)
    importEpisodes(snapshot.episodes, episodeDates, firstImport)
  }

  suspend fun removeMoviePlay(
    movieId: IdTmdb,
    play: Play,
  ) {
    val playId = requireNotNull(play.id)
    val id = movieId.id
    val movie = requireNotNull(movies.myMovies.load(movieId))
    val saved = movies.myMovies.watchHistory(movie)
    check(saved.size > 1 && play in saved)
    check(local.mdbListSyncQueue.getAll().none { it.type == Type.MOVIE && it.idTmdb == id })

    remote.removePlay(playId)
    val remaining = remote.fetchMovieHistory(id)
    check(playId !in remaining)
    transactions.withTransaction {
      val current = local.myMovies.getById(id)
      check(current?.updatedAt == movie.updatedAt && current.createdAt == movie.createdAt)
      val localFirst = saved.last().takeIf { it.id == null }?.watchedAt
      val latest = remaining.values.maxOrNull()
      if (latest != null) {
        val first = minOf(localFirst ?: latest, remaining.values.min())
        movies.myMovies.insert(movieId, dateFromMillis(latest), first)
        local.mdbListSyncLog.record(listOf(MdbListSyncLog("watched:movie", id, latest)))
      } else {
        if (localFirst == null) {
          movies.myMovies.delete(movieId)
        } else {
          movies.myMovies.insert(movieId, dateFromMillis(localFirst))
        }
        local.mdbListSyncLog.forget("watched:movie", listOf(id))
      }
      local.mdbListSyncLog.replace(MOVIE_PLAYS + id, remaining)
    }
  }

  private fun dates(items: List<WatchedItem>) =
    items.associate {
      require(it.tmdb > 0)
      it.tmdb to requireNotNull(it.last_watched_at.toUtcDateTime())
    }

  private suspend fun importMovies(
    dates: Map<Long, ZonedDateTime>,
    refreshDates: Boolean,
    firstImport: Boolean,
  ) {
    val key = "watched:movie"
    val previous = local.mdbListSyncLog.get(key).associate { it.id to it.version }
    val latestDates = dates.mapValues { it.value.toMillis() }
    val changed = previous.any { (id, time) -> latestDates[id] != time }
    val plays = if (refreshDates || changed) remote.fetchMoviePlays(dates.keys) else null
    val missing = dates.keys - local.myMovies.getAllTmdbIds().toSet()
    val unavailable = catalog.ensure(Mode.MOVIES, missing, skipUnavailable = true)
    val available = dates - unavailable
    transactions.withTransaction {
      val previousFirst = if (plays == null) emptyMap() else replaceMoviePlays(plays)
      val current = local.myMovies.getAll().associateBy { it.idTmdb }
      val hidden = local.archiveMovies.getAllTmdbIds().toSet()
      val watchedNow = mutableMapOf<Long, Long>()
      for ((id, date) in available) {
        if (id in hidden) continue
        val movie = current[id]
        val watched = movie?.updatedAt
        val latest = latestDates.getValue(id)
        if (watched != latest && previous[id] == latest) continue
        if (watched != null && watched != previous[id] && watched > latest) continue
        val first = plays?.get(id)?.values?.minOrNull()
        val confirmed = movie != null && movie.createdAt == previousFirst[MOVIE_PLAYS + id] && watched == previous[id]
        val added = if (first != null && confirmed) {
          minOf(first, latest)
        } else {
          minOf(movie?.createdAt ?: latest, first ?: latest, latest)
        }
        if (movie?.updatedAt == latest && movie.createdAt == added) continue
        movies.myMovies.insert(IdTmdb(id), date, added.takeIf { it < latest })
        if (movie == null) watchedNow[id] = added
      }
      if (!firstImport) ratingPrompts.holdImported(RatingType.MOVIE, watchedNow)
      for ((id, date) in previous) {
        val movie = current[id] ?: continue
        if (id in dates || movie.updatedAt != date) continue
        val first = previousFirst[MOVIE_PLAYS + id]
        if (first != null && movie.createdAt < first) {
          movies.myMovies.insert(IdTmdb(id), dateFromMillis(movie.createdAt))
        } else {
          movies.myMovies.delete(IdTmdb(id))
        }
      }
      local.mdbListSyncLog.replace(key, latestDates - unavailable)
    }
  }

  private suspend fun replaceMoviePlays(plays: Map<Long, Map<Long, Long>>): Map<String, Long> {
    val previous = local.mdbListSyncLog.getMoviePlays().groupBy { it.bucket }
    val incoming = plays.mapKeys { MOVIE_PLAYS + it.key }
    for (bucket in previous.keys + incoming.keys) {
      val saved = previous[bucket].orEmpty().associate { it.id to it.version }
      val updated = incoming[bucket].orEmpty()
      if (saved != updated) local.mdbListSyncLog.replace(bucket, updated)
    }
    return previous.mapValues { (_, entries) -> entries.minOf { it.version } }
  }

  private suspend fun syncFirstShowWatches(
    items: List<WatchedItem>,
    dates: Map<Long, ZonedDateTime>,
    removedShows: Set<Long>,
    firstImport: Boolean,
  ) {
    val byShow = items.groupBy { requireNotNull(it.show) }
    val saved = local.mdbListSyncLog.get(FIRST_SHOW_WATCH).associate { it.id to it.version }
    val retained = saved - removedShows
    val needsPlays = byShow.keys.any { firstImport || it !in retained }
    val plays = if (needsPlays) remote.fetchFirstShowWatches(items) else emptyMap()
    val first = retained + byShow.mapValues { (id, episodes) ->
      val earliest = episodes.minOf { dates.getValue(it.tmdb).toMillis() }
      minOf(earliest, retained[id] ?: earliest, plays[id] ?: earliest)
    }
    if (first != saved) local.mdbListSyncLog.replace(FIRST_SHOW_WATCH, first)
  }

  private suspend fun importEpisodes(
    items: List<WatchedItem>,
    dates: Map<Long, ZonedDateTime>,
    firstImport: Boolean,
  ) {
    val key = "watched:episode"
    val previous = local.mdbListSyncLog.get(key).associate { it.id to it.version }
    val byShow = items.groupBy { requireNotNull(it.show) }
    val localWatched = local.episodes.getAllWatched().associateBy { it.idTmdb }
    val removedShows = (previous.keys - dates.keys).mapNotNull { localWatched[it]?.idShowTmdb }.toSet()
    val active = items.filter { it.tmdb in localWatched || previous[it.tmdb] != dates.getValue(it.tmdb).toMillis() }
    syncFirstShowWatches(active, dates, removedShows, firstImport = previous.isEmpty())
    val affected = byShow.keys + removedShows
    val confirmed = mutableMapOf<Long, Long>()
    for (showId in affected) {
      val watched = byShow[showId].orEmpty().associate { it.tmdb to dates.getValue(it.tmdb) }
      if (watched.isNotEmpty() && !catalog.ensureEpisodes(showId, watched.keys, skipUnavailable = true)) {
        for (id in watched.keys) previous[id]?.let { confirmed[id] = it }
        continue
      }
      val versions = watched.mapValues { it.value.toMillis() }
      transactions.withTransaction {
        val watchedNow = episodesManager.mergeWatchedEpisodes(showId, watched, previous)
        if (!firstImport) {
          ratingPrompts.holdImported(RatingType.EPISODE, watchedNow.associateWith { versions.getValue(it) })
        }
      }
      confirmed += versions
    }
    local.mdbListSyncLog.replace(key, confirmed)
  }
}
