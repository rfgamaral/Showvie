package com.michaldrabik.data_local.sources

import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type

interface MdbListSyncQueueLocalDataSource {
  suspend fun insert(items: List<MdbListSyncQueue>)

  suspend fun getAll(): List<MdbListSyncQueue>

  suspend fun deleteAll(
    ids: List<Long>,
    type: Type,
  )

  suspend fun deleteAll()

  suspend fun deleteAllForList(idList: Long)

  suspend fun delete(items: List<MdbListSyncQueue>)
}
