package com.michaldrabik.ui_base.mdblist.quicksync

import androidx.work.WorkManager
import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickSyncManager @Inject constructor(
  private val session: MdbListSession,
  private val settingsRepository: SettingsRepository,
  private val local: LocalDataSource,
  private val workManager: WorkManager,
) {
  private val queue get() = local.mdbListSyncQueue

  suspend fun scheduleEpisodes(ids: List<Long>) = enqueue(Type.EPISODE, ids)

  suspend fun scheduleUnwatched(episodesIds: List<Long>) = enqueue(Type.EPISODE, episodesIds, remove = true)

  suspend fun scheduleMovies(ids: List<Long>) = enqueue(Type.MOVIE, ids)

  suspend fun scheduleShowsWatchlist(showsIds: List<Long>) = enqueue(Type.SHOW_WATCHLIST, showsIds)

  suspend fun scheduleMoviesWatchlist(moviesIds: List<Long>) = enqueue(Type.MOVIE_WATCHLIST, moviesIds)

  suspend fun scheduleAddToList(
    idTmdb: Long,
    idList: Long,
    type: Mode,
  ) = enqueue(listType(type), listOf(idTmdb), idList = idList)

  suspend fun scheduleRemoveFromList(
    idTmdb: Long,
    idList: Long,
    type: Mode,
  ) = enqueue(listType(type), listOf(idTmdb), idList = idList, remove = true)

  suspend fun scheduleStatus(
    id: Long,
    onHold: Boolean,
    remove: Boolean = false,
  ) = enqueue(Type.DROPPED, listOf(id), onHold = onHold, remove = remove)

  suspend fun clearEpisodes(episodesIds: List<Long>) = clear(Type.EPISODE, episodesIds)

  suspend fun clearMovies(moviesIds: List<Long>) = clear(Type.MOVIE, moviesIds)

  suspend fun clearWatchlistShows(showsIds: List<Long>) = clear(Type.SHOW_WATCHLIST, showsIds)

  suspend fun clearWatchlistMovies(moviesIds: List<Long>) = clear(Type.MOVIE_WATCHLIST, moviesIds)

  suspend fun clearHiddenShows(ids: List<Long>) = clear(Type.DROPPED, ids)

  suspend fun isAnyScheduled() = session.isAuthorized() && queue.getAll().isNotEmpty()

  private fun listType(type: Mode) = if (type == Mode.SHOWS) Type.LIST_ITEM_SHOW else Type.LIST_ITEM_MOVIE

  private suspend fun clear(
    type: Type,
    ids: List<Long>,
  ) {
    ids.chunked(500).forEach { queue.deleteAll(it, type) }
  }

  private suspend fun enqueue(
    type: Type,
    ids: List<Long>,
    idList: Long = 0,
    remove: Boolean = false,
    onHold: Boolean = false,
  ) {
    if (ids.isEmpty() || !session.isAuthorized()) return
    val settings = settingsRepository.load()
    if (!settings.mdbListQuickSyncEnabled) return
    if (remove && type != Type.DROPPED && !settings.mdbListQuickRemoveEnabled) return
    for (batch in ids.distinct().chunked(500)) {
      val dates = when {
        remove -> emptyMap()
        type == Type.EPISODE -> local.episodes.getAll(batch).filter { it.isWatched }.associate {
          it.idTmdb to it.lastWatchedAt?.toMillis()
        }
        type == Type.MOVIE -> local.myMovies.getAll(batch).associate { it.idTmdb to it.updatedAt }
        else -> emptyMap()
      }
      queue.insert(
        batch.mapNotNull {
          if (!remove && (type == Type.EPISODE || type == Type.MOVIE) && it !in dates) return@mapNotNull null
          MdbListSyncQueue(
            idTmdb = it,
            idList = idList,
            type = type,
            remove = remove,
            watchedAt = dates[it],
            onHold = onHold,
          )
        },
      )
    }
    QuickSyncWorker.schedule(workManager)
  }
}
