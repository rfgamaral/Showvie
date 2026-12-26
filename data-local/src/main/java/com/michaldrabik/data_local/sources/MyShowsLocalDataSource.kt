package com.michaldrabik.data_local.sources

import com.michaldrabik.data_local.database.model.MyShow
import com.michaldrabik.data_local.database.model.Show

interface MyShowsLocalDataSource {

  suspend fun getAll(): List<Show>

  data class Entry(
    val idTmdb: Long,
    val title: String,
    val addedAt: Long,
    val lastWatchedAt: Long?,
    val firstWatchedAt: Long?,
  )

  suspend fun getForBackup(): List<Entry>

  suspend fun getAll(ids: List<Long>): List<Show>

  suspend fun getAllRecent(limit: Int): List<Show>

  suspend fun getAllTmdbIds(): List<Long>

  suspend fun getById(tmdbId: Long): Show?

  suspend fun updateWatchedAt(
    tmdbId: Long,
    watchedAt: Long,
  )

  suspend fun insert(shows: List<MyShow>)

  suspend fun deleteById(tmdbId: Long)

  suspend fun checkExists(tmdbId: Long): Boolean
}
