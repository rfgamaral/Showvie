package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.repository.mappers.UserRatingsMapper
import javax.inject.Inject

class MdbListRatings @Inject constructor(
  private val local: LocalDataSource,
  private val remote: MdbListApi,
  private val mapper: UserRatingsMapper,
  private val transactions: TransactionsProvider,
) {
  suspend fun sync() {
    val ratings = remote.fetchRatings()
    val buckets = mapOf(
      "movie" to ratings.movies,
      "show" to ratings.shows,
      "season" to ratings.seasons,
      "episode" to ratings.episodes,
    )
    for ((type, items) in buckets) {
      val key = "ratings:$type"
      val incoming = items.map { mapper.fromNetwork(it, type) }.associateBy { it.idTmdb }
      transactions.withTransaction {
        val previous = local.mdbListSyncLog.get(key).associate { it.id to it.version }
        val current = local.ratings.getAllByType(type).associateBy { it.idTmdb }
        val changes = incoming.values.mapNotNull { item ->
          val old = current[item.idTmdb]
          val confirmed = previous[item.idTmdb]
          if (confirmed == item.ratedAt.toMillis() && old?.ratedAt?.toMillis() != confirmed) return@mapNotNull null
          if (old != null && old.ratedAt.isAfter(item.ratedAt) && confirmed != old.ratedAt.toMillis()) {
            return@mapNotNull null
          }
          if (old?.rating == item.rating && old.ratedAt.toMillis() == item.ratedAt.toMillis()) return@mapNotNull null
          item.copy(
            idShowTmdb = item.idShowTmdb ?: old?.idShowTmdb,
            seasonNumber = item.seasonNumber ?: old?.seasonNumber,
            episodeNumber = item.episodeNumber ?: old?.episodeNumber,
          )
        }
        previous.forEach { (id, version) ->
          if (id !in incoming && current[id]?.ratedAt?.toMillis() == version) local.ratings.deleteByType(id, type)
        }
        changes.chunked(500).forEach { local.ratings.replaceAll(it, type) }
        local.mdbListSyncLog.replace(key, incoming.mapValues { it.value.ratedAt.toMillis() })
      }
    }
  }

  suspend fun upload(
    batch: List<Rating>,
    remove: Boolean,
  ) {
    val request = mapper.toNetwork(batch, remove)
    if (remove) {
      remote.deleteRatings(request)
      batch.groupBy { it.type }.forEach { (type, items) ->
        local.mdbListSyncLog.forget("ratings:$type", items.map { it.idTmdb })
      }
    } else {
      remote.postRatings(request)
      local.mdbListSyncLog.record(batch.map { MdbListSyncLog("ratings:${it.type}", it.idTmdb, it.ratedAt.toMillis()) })
    }
  }
}
