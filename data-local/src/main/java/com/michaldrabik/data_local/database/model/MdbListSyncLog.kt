package com.michaldrabik.data_local.database.model

import androidx.room.Entity

@Entity(tableName = "mdblist_sync_log", primaryKeys = ["bucket", "id"])
data class MdbListSyncLog(
  val bucket: String,
  val id: Long,
  val version: Long,
)
