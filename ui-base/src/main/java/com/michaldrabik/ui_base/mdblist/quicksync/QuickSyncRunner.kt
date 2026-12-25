package com.michaldrabik.ui_base.mdblist.quicksync

import com.michaldrabik.common.Mode
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.RejectedItemsException
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.ui_base.mdblist.MdbListCollection
import com.michaldrabik.ui_base.mdblist.MdbListLists
import com.michaldrabik.ui_base.mdblist.MdbListRatings
import com.michaldrabik.ui_base.mdblist.watchlistDates
import retrofit2.HttpException
import java.time.Instant
import javax.inject.Inject

class QuickSyncRunner @Inject constructor(
  private val remote: MdbListApi,
  private val local: LocalDataSource,
  private val lists: MdbListLists,
  private val collection: MdbListCollection,
  private val ratings: MdbListRatings,
) {
  data class Outcome(
    val uploaded: Int,
    val rejected: Set<String>,
  )

  private fun batches(items: List<MdbListSyncQueue>) =
    items.groupBy { it.copy(id = 0, idTmdb = 0, watchedAt = null, rating = null) }

  internal suspend fun uploadExisting(items: List<MdbListSyncQueue>) {
    for ((key, group) in batches(items)) {
      group.chunked(200).forEach { send(key, it) }
    }
  }

  suspend fun run(): Outcome {
    val batches = batches(local.mdbListSyncQueue.getAll())
    var uploaded = 0
    val rejected = mutableSetOf<String>()
    for ((key, group) in batches) {
      for (batch in group.chunked(200)) {
        try {
          uploaded += send(key, batch)
          local.mdbListSyncQueue.delete(batch)
        } catch (error: Exception) {
          if (error !is RejectedItemsException &&
            !(error is HttpException && error.code() in listOf(400, 403, 404, 422))
          ) {
            throw error
          }
          rejected += when (key.type) {
            Type.EPISODE, Type.MOVIE -> "history"
            Type.SHOW_WATCHLIST, Type.MOVIE_WATCHLIST -> "watchlist"
            Type.DROPPED -> "dropped"
            Type.RATE_SHOW, Type.RATE_MOVIE, Type.RATE_SEASON, Type.RATE_EPISODE -> "ratings"
            Type.LIST_ITEM_SHOW, Type.LIST_ITEM_MOVIE -> "lists"
          }
        }
      }
    }
    return Outcome(uploaded, rejected)
  }

  private suspend fun send(
    key: MdbListSyncQueue,
    batch: List<MdbListSyncQueue>,
  ): Int {
    val ids = batch.map { it.idTmdb }
    val changes = batch.map {
      SyncRequest.Change(
        ids = TmdbId(it.idTmdb),
        watched_at = it.watchedAt?.let { time -> Instant.ofEpochMilli(time).toString() },
      )
    }
    var versions = emptyMap<Long, Long>()
    val bucket = when (key.type) {
      Type.EPISODE, Type.MOVIE -> {
        val episodes = key.type == Type.EPISODE
        val request = if (episodes) SyncRequest(episodes = changes) else SyncRequest(movies = changes)
        if (key.remove) remote.postDeleteProgress(request) else remote.postSyncWatched(request)
        if (episodes) "watched:episode" else "watched:movie"
      }
      Type.SHOW_WATCHLIST, Type.MOVIE_WATCHLIST -> {
        val shows = key.type == Type.SHOW_WATCHLIST
        versions = local.watchlistDates(if (shows) Mode.SHOWS else Mode.MOVIES)
        remote.postSyncWatchlist(if (shows) SyncRequest(shows = changes) else SyncRequest(movies = changes))
        if (shows) "watchlist:show" else "watchlist:movie"
      }
      Type.RATE_SHOW, Type.RATE_MOVIE, Type.RATE_SEASON, Type.RATE_EPISODE -> {
        ratings.upload(batch.map { requireNotNull(it.rating) }, key.remove)
        return batch.size
      }
      Type.DROPPED -> return collection.changeStatus(ids, key.onHold.takeUnless { key.remove })
      Type.LIST_ITEM_SHOW, Type.LIST_ITEM_MOVIE -> {
        val list = local.customLists.getById(key.idList) ?: return 0
        val id = list.idMdbList ?: if (key.remove) return 0 else lists.create(list)
        val shows = key.type == Type.LIST_ITEM_SHOW
        if (!key.remove) {
          val type = if (shows) Mode.SHOWS else Mode.MOVIES
          versions = local.customListsItems
            .getItemsById(key.idList)
            .filter { it.type == type.type }
            .associate { it.idTmdb to it.createdAt }
        }
        remote.changeListItems(
          id,
          shows = if (shows) ids else emptyList(),
          movies = if (shows) emptyList() else ids,
          remove = key.remove,
        )
        if (shows) "list:$id:show" else "list:$id:movie"
      }
    }
    if (key.remove) {
      local.mdbListSyncLog.forget(bucket, ids)
    } else {
      val log = batch.map { MdbListSyncLog(bucket, it.idTmdb, it.watchedAt ?: versions[it.idTmdb] ?: 0L) }
      local.mdbListSyncLog.record(log)
    }
    return batch.size
  }
}
