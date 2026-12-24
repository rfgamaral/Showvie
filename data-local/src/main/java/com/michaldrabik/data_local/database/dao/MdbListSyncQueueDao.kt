package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.sources.MdbListSyncQueueLocalDataSource

@Dao
interface MdbListSyncQueueDao : MdbListSyncQueueLocalDataSource {

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  override suspend fun insert(items: List<MdbListSyncQueue>)

  @Delete
  override suspend fun delete(items: List<MdbListSyncQueue>)

  @Query("SELECT * FROM mdblist_sync_queue ORDER BY id")
  override suspend fun getAll(): List<MdbListSyncQueue>

  @Query("DELETE FROM mdblist_sync_queue WHERE id_tmdb IN (:ids) AND type = :type")
  override suspend fun deleteAll(
    ids: List<Long>,
    type: Type,
  )

  @Query("DELETE FROM mdblist_sync_queue")
  override suspend fun deleteAll()

  @Query("DELETE FROM mdblist_sync_queue WHERE id_list = :idList")
  override suspend fun deleteAllForList(idList: Long)
}
