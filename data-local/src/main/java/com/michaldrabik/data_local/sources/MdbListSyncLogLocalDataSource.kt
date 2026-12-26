package com.michaldrabik.data_local.sources

import com.michaldrabik.data_local.database.model.MdbListSyncLog

interface MdbListSyncLogLocalDataSource {
  suspend fun get(bucket: String): List<MdbListSyncLog>

  suspend fun getMoviePlays(): List<MdbListSyncLog>

  suspend fun record(items: List<MdbListSyncLog>)

  suspend fun forget(
    bucket: String,
    ids: List<Long>,
  )

  suspend fun replace(
    bucket: String,
    versions: Map<Long, Long>,
  )

  suspend fun clearAccount()
}
