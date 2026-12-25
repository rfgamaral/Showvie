package com.michaldrabik.ui_base.mdblist

import android.content.SharedPreferences
import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Named

data class UploadReview(
  val movies: Int,
  val episodes: Int,
  val watchlist: Int,
  val ratings: Int,
  val statuses: Int,
  val lists: Int,
  val listItems: Int,
  val confirmation: ByteArray,
)

internal data class ExistingData(
  val changes: List<MdbListSyncQueue>,
  val lists: List<ListUpload>,
) {
  fun review(connection: String): UploadReview? {
    if (changes.isEmpty() && lists.isEmpty()) return null
    val token = MessageDigest.getInstance("SHA-256")
    token.update(connection.toByteArray())
    changes.forEach { token.update(it.toString().toByteArray()) }
    lists.forEach { token.update(it.toString().toByteArray()) }
    return UploadReview(
      movies = changes.count { it.type == Type.MOVIE },
      episodes = changes.count { it.type == Type.EPISODE },
      watchlist = changes.count { it.type == Type.SHOW_WATCHLIST || it.type == Type.MOVIE_WATCHLIST },
      ratings = changes.count { it.rating != null },
      statuses = changes.count { it.type == Type.DROPPED },
      lists = lists.count { it.remoteId == null || it.renameFrom != null },
      listItems = lists.sumOf { it.additions.size },
      confirmation = token.digest(),
    )
  }
}

class MdbListUploads @Inject constructor(
  private val local: LocalDataSource,
  private val onHold: OnHoldItemsRepository,
  private val lists: MdbListLists,
  private val runner: QuickSyncRunner,
  private val account: MdbListAccount,
  @Named("networkPreferences") private val preferences: SharedPreferences,
) {
  internal companion object {
    const val CONNECTION = "sync_connection"
    const val INITIAL_REVIEW = "initial_review"
  }

  private val connection get() = preferences.getString(CONNECTION, null).orEmpty()

  suspend fun firstReview(): UploadReview? {
    if (!preferences.getBoolean(INITIAL_REVIEW, false)) return null
    return account.syncLock.withLock {
      if (!preferences.getBoolean(INITIAL_REVIEW, false)) return@withLock null
      if (preferences.getLong(MdbListSyncWorker.LAST_FULL_IMPORT, 0) == 0L) return@withLock null
      if (hasPendingUploads()) return@withLock null
      val review = review()
      preferences.edit().remove(INITIAL_REVIEW).apply()
      review
    }
  }

  suspend fun hasPendingUploads() = local.mdbListSyncQueue.getAll().isNotEmpty()

  suspend fun review(): UploadReview? =
    withContext(Dispatchers.IO) {
      if (preferences.getLong(MdbListSyncWorker.LAST_FULL_IMPORT, 0) == 0L) return@withContext null
      existingData().review(connection)
    }

  internal suspend fun upload(confirmation: ByteArray): Boolean {
    val data = existingData()
    val review = data.review(connection) ?: return true
    if (!review.confirmation.contentEquals(confirmation)) return false
    runner.uploadExisting(data.changes)
    data.lists.forEach { lists.upload(it) }
    return true
  }

  private suspend fun confirmed(key: String) = local.mdbListSyncLog.get(key).associate { it.id to it.version }

  internal suspend fun existingData(): ExistingData {
    val changes = mutableListOf<MdbListSyncQueue>()
    val movies = confirmed("watched:movie")
    val episodes = confirmed("watched:episode")
    val history = local.episodes.getAllWatched()

    fun watch(
      type: Type,
      id: Long,
      date: Long?,
      saved: Long?,
    ) {
      if (saved != null && (date == null || date / 1000 <= saved / 1000)) return
      changes += MdbListSyncQueue(idTmdb = id, type = type, watchedAt = date)
    }

    local.myMovies.getAll().forEach { watch(Type.MOVIE, it.idTmdb, it.updatedAt, movies[it.idTmdb]) }
    history.forEach { watch(Type.EPISODE, it.idTmdb, it.lastWatchedAt?.toMillis(), episodes[it.idTmdb]) }
    for (mode in Mode.entries) {
      val saved = confirmed("watchlist:${mode.type}")
      val type = if (mode == Mode.SHOWS) Type.SHOW_WATCHLIST else Type.MOVIE_WATCHLIST
      for (id in local.watchlistDates(mode).keys - saved.keys) {
        changes += MdbListSyncQueue(idTmdb = id, type = type)
      }
    }
    for (type in Type.entries) {
      val ratingType = type.ratingType ?: continue
      val saved = confirmed("ratings:$ratingType")
      for (rating in local.ratings.getAllByType(ratingType)) {
        val date = saved[rating.idTmdb]
        if (date != null && rating.ratedAt.toMillis() <= date) continue
        val item = if (ratingType == "season" && (rating.idShowTmdb == null || rating.seasonNumber == null)) {
          val season = local.seasons.getById(rating.idTmdb) ?: continue
          rating.copy(idShowTmdb = season.idShowTmdb, seasonNumber = season.seasonNumber)
        } else {
          rating
        }
        changes += MdbListSyncQueue(idTmdb = item.idTmdb, type = type, rating = item)
      }
    }
    val statuses = confirmed("dropped")
    val watchedShows = history.map { it.idShowTmdb }.toSet()
    val held = onHold.getAll().map { it.id }.toSet()
    for (id in (held + local.archiveShows.getAllTmdbIds()).intersect(watchedShows)) {
      val paused = id in held
      if (statuses[id] == (if (paused) 1L else 0L)) continue
      changes += MdbListSyncQueue(idTmdb = id, type = Type.DROPPED, onHold = paused)
    }
    return ExistingData(changes.sortedWith(compareBy({ it.type }, { it.idTmdb })), lists.pending())
  }
}
