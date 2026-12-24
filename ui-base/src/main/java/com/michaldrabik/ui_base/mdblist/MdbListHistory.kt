package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.WatchedItem
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.IdTmdb
import java.time.ZonedDateTime
import javax.inject.Inject

class MdbListHistory @Inject constructor(
  private val local: LocalDataSource,
  private val remote: MdbListApi,
  private val catalog: SyncCatalog,
  private val episodesManager: EpisodesManager,
  private val movies: MoviesRepository,
  private val shows: ShowsRepository,
  private val transactions: TransactionsProvider,
) {
  suspend fun sync() {
    val snapshot = remote.fetchWatched()
    val movieDates = dates(snapshot.movies)
    val episodeDates = dates(snapshot.episodes)
    importMovies(movieDates)
    importEpisodes(snapshot.episodes, episodeDates)
  }

  private fun dates(items: List<WatchedItem>) =
    items.associate {
      require(it.tmdb > 0)
      it.tmdb to requireNotNull(it.last_watched_at.toUtcDateTime())
    }

  private suspend fun importMovies(dates: Map<Long, ZonedDateTime>) {
    val key = "watched:movie"
    val previous = local.mdbListSyncLog.get(key).associate { it.id to it.version }
    val missing = dates.keys - local.myMovies.getAllTmdbIds().toSet()
    val unavailable = catalog.ensure(Mode.MOVIES, missing, skipUnavailable = true)
    val available = dates - unavailable
    transactions.withTransaction {
      val current = local.myMovies.getAll().associate { it.idTmdb to it.updatedAt }
      val hidden = local.archiveMovies.getAllTmdbIds().toSet()
      for ((id, date) in available) {
        val watched = current[id]
        if (id in hidden || watched == date.toMillis() || previous[id] == date.toMillis()) continue
        if (watched == null || watched == previous[id] || watched < date.toMillis()) {
          movies.myMovies.insert(IdTmdb(id), date)
        }
      }
      for ((id, date) in previous) {
        if (id !in dates && current[id] == date) movies.myMovies.delete(IdTmdb(id))
      }
      local.mdbListSyncLog.replace(key, available.mapValues { it.value.toMillis() })
    }
  }

  private suspend fun importEpisodes(
    items: List<WatchedItem>,
    dates: Map<Long, ZonedDateTime>,
  ) {
    val key = "watched:episode"
    val previous = local.mdbListSyncLog.get(key).associate { it.id to it.version }
    val byShow = items.groupBy { requireNotNull(it.show) }
    val removed = local.episodes.getAllWatched().filter { it.idTmdb in previous && it.idTmdb !in dates }
    val affected = byShow.keys + removed.map { it.idShowTmdb }
    val confirmed = mutableMapOf<Long, Long>()
    for (showId in affected) {
      val watched = byShow[showId].orEmpty().associate { it.tmdb to dates.getValue(it.tmdb) }
      if (watched.isNotEmpty() && !catalog.ensureEpisodes(showId, watched.keys, skipUnavailable = true)) {
        for (id in watched.keys) previous[id]?.let { confirmed[id] = it }
        continue
      }
      val last = episodesManager.mergeWatchedEpisodes(showId, watched, previous)
      val id = IdTmdb(showId)
      if (last != null && !shows.myShows.exists(id) && !shows.hiddenShows.exists(id)) {
        shows.myShows.insert(id, last)
      }
      watched.mapValuesTo(confirmed) { it.value.toMillis() }
    }
    local.mdbListSyncLog.replace(key, confirmed)
  }
}
