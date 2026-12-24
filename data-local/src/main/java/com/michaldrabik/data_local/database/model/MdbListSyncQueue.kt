package com.michaldrabik.data_local.database.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "mdblist_sync_queue",
  indices = [Index(value = ["type", "id_tmdb", "id_list"], unique = true)],
)
data class MdbListSyncQueue(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "id_tmdb") val idTmdb: Long,
  @ColumnInfo(name = "id_list") val idList: Long = 0,
  val type: Type,
  val remove: Boolean = false,
  @ColumnInfo(name = "watched_at") val watchedAt: Long? = null,
  @ColumnInfo(name = "on_hold") val onHold: Boolean = false,
  @Embedded(prefix = "rating_") val rating: Rating? = null,
) {
  enum class Type(
    val ratingType: String? = null,
  ) {
    EPISODE,
    MOVIE,
    SHOW_WATCHLIST,
    MOVIE_WATCHLIST,
    LIST_ITEM_SHOW,
    LIST_ITEM_MOVIE,
    DROPPED,
    RATE_SHOW("show"),
    RATE_MOVIE("movie"),
    RATE_SEASON("season"),
    RATE_EPISODE("episode"),
  }
}
