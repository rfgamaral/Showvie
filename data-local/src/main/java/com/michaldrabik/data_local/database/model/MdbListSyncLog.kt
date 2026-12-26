package com.michaldrabik.data_local.database.model

import androidx.room.Entity

@Entity(tableName = "mdblist_sync_log", primaryKeys = ["bucket", "id"])
data class MdbListSyncLog(
  val bucket: String,
  val id: Long,
  val version: Long,
) {
  companion object {
    const val FIRST_SHOW_WATCH = "first:show"
    const val MOVIE_PLAYS = "plays:movie:"
  }
}
