package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListStatusLocal
import com.michaldrabik.ui_model.IdTmdb
import javax.inject.Inject

class MdbListCollection @Inject constructor(
  private val local: LocalDataSource,
  private val remote: MdbListApi,
  private val catalog: SyncCatalog,
  private val movies: MoviesRepository,
  private val shows: ShowsRepository,
  private val onHold: OnHoldItemsRepository,
  private val pinned: PinnedItemsRepository,
  private val transactions: TransactionsProvider,
  private val events: EventsManager,
) {
  suspend fun watchlist() {
    val items = remote.fetchWatchlist()
    for (mode in Mode.entries) {
      val key = "watchlist:${mode.type}"
      val isShow = mode == Mode.SHOWS
      val incoming = (if (isShow) items.shows else items.movies).associateBy { it.tmdbId() }
      val ids = incoming.keys
      val saved = if (isShow) local.watchlistShows.getAllTmdbIds() else local.watchlistMovies.getAllTmdbIds()
      val unavailable = catalog.ensure(mode, ids - saved.toSet(), skipUnavailable = true)
      transactions.withTransaction {
        val current = local.watchlistDates(mode)
        val confirmed = mutableMapOf<Long, Long>()
        for ((_, id, version) in local.mdbListSyncLog.get(key)) {
          if (id in ids || current[id] != version) continue
          if (isShow) shows.watchlistShows.delete(IdTmdb(id)) else local.watchlistMovies.deleteById(id)
        }
        for ((tmdb, item) in incoming) {
          if (tmdb in unavailable) continue
          val date = item.watchlist_at.toUtcDateTime()?.toMillis() ?: current[tmdb] ?: nowUtcMillis()
          confirmed[tmdb] = date
          if (date == current[tmdb]) continue
          val id = IdTmdb(tmdb)
          when (mode) {
            Mode.SHOWS -> if (!shows.hiddenShows.exists(id) &&
              local.episodes.getWatchedCount(tmdb) == 0
            ) {
              shows.watchlistShows.insert(id, date)
            }
            Mode.MOVIES -> if (!movies.hiddenMovies.exists(id) &&
              !movies.myMovies.exists(id)
            ) {
              movies.watchlistMovies.insert(id, date)
            }
          }
        }
        local.mdbListSyncLog.replace(key, confirmed)
      }
    }
  }

  suspend fun status() {
    val statuses = remote.fetchDroppedShows().associate { it.show.tmdbId() to it.on_hold }
    val previous = local.mdbListSyncLog.get("dropped").associate { it.id to (it.version == 1L) }
    val unavailable = catalog.ensure(Mode.SHOWS, statuses.keys, skipUnavailable = true).toMutableSet()
    val hidden = local.archiveShows.getAllTmdbIds().toSet()
    val held = onHold.getAll().map { it.id }.toSet()
    for ((tmdb, paused) in previous) {
      if (tmdb in statuses) continue
      val id = IdTmdb(tmdb)
      if (paused && tmdb in held) {
        onHold.removeItem(id)
      } else if (!paused && tmdb in hidden) {
        shows.hiddenShows.delete(id)
        if (local.episodes.getWatchedCount(id.id) > 0) follow(id)
      }
    }
    for ((tmdb, paused) in statuses) {
      if (tmdb in unavailable) continue
      val id = IdTmdb(tmdb)
      if (previous[tmdb] == paused || (paused && tmdb in held) || (!paused && tmdb in hidden)) continue
      if (tmdb !in previous && (tmdb in held || tmdb in hidden)) continue
      if (paused) {
        if (!follow(id)) {
          unavailable.add(tmdb)
          continue
        }
        onHold.addItem(id)
      } else {
        onHold.removeItem(id)
        shows.hiddenShows.insert(id)
      }
      pinned.removeShowPinnedItem(id)
    }
    local.mdbListSyncLog.replace("dropped", (statuses - unavailable).mapValues { if (it.value) 1L else 0L })
  }

  suspend fun changeStatus(
    ids: List<Long>,
    onHold: Boolean?,
  ): Int {
    val missing = remote.changeStatus(ids, onHold)
    if (onHold == null) {
      local.mdbListSyncLog.forget("dropped", ids)
      return ids.size
    }
    val version = if (onHold) 1L else 0L
    val synced = ids - missing
    local.mdbListSyncLog.record(synced.map { MdbListSyncLog("dropped", it, version) })
    if (missing.isNotEmpty()) events.sendEvent(MdbListStatusLocal)
    return synced.size
  }

  private suspend fun follow(id: IdTmdb): Boolean {
    if (shows.myShows.exists(id)) return true
    if (!catalog.ensureEpisodes(id.id, skipUnavailable = true)) return false
    val watchedAt = local.episodes.getLatestWatchTime(id.id)
    shows.myShows.insert(id, watchedAt ?: 0L, addedAt = local.episodes.getFirstWatchTime(id.id))
    return true
  }
}

internal suspend fun LocalDataSource.watchlistDates(mode: Mode) =
  when (mode) {
    Mode.SHOWS -> watchlistShows.getAll().associate { it.idTmdb to it.createdAt }
    Mode.MOVIES -> watchlistMovies.getAll().associate { it.idTmdb to it.createdAt }
  }
