package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.sources.MdbListSyncLogLocalDataSource

@Dao
interface MdbListSyncLogDao : MdbListSyncLogLocalDataSource {
  @Query("SELECT * FROM mdblist_sync_log WHERE bucket = :bucket")
  override suspend fun get(bucket: String): List<MdbListSyncLog>

  @Upsert
  override suspend fun record(items: List<MdbListSyncLog>)

  @Query("DELETE FROM mdblist_sync_log WHERE bucket = :bucket AND id IN (:ids)")
  override suspend fun forget(
    bucket: String,
    ids: List<Long>,
  )

  @Query("DELETE FROM mdblist_sync_log WHERE bucket = :bucket")
  suspend fun delete(bucket: String)

  @Query("DELETE FROM mdblist_sync_log")
  override suspend fun deleteAll()

  @Transaction
  override suspend fun replace(
    bucket: String,
    versions: Map<Long, Long>,
  ) {
    delete(bucket)
    record(versions.map { (id, version) -> MdbListSyncLog(bucket, id, version) })
  }
}
