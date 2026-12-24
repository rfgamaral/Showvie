package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.michaldrabik.data_local.database.model.Show
import com.michaldrabik.data_local.database.model.ShowSearch
import com.michaldrabik.data_local.sources.ShowsLocalDataSource

@Dao
interface ShowsDao :
  BaseDao<Show>,
  ShowsLocalDataSource {

  @Query("SELECT * FROM shows")
  override suspend fun getAll(): List<Show>

  @Query("SELECT * FROM shows WHERE id_tmdb IN (:ids)")
  override suspend fun getAll(ids: List<Long>): List<Show>

  @Query("SELECT shows.id_tmdb, shows.title FROM shows")
  override suspend fun getAllForSearch(): List<ShowSearch>

  @Transaction
  override suspend fun getAllChunked(ids: List<Long>): List<Show> =
    ids
      .chunked(500)
      .fold(mutableListOf()) { acc, chunk ->
        acc += getAll(chunk)
        acc
      }

  @Query("SELECT * FROM shows WHERE id_tmdb == :tmdbId")
  override suspend fun getById(tmdbId: Long): Show?

  @Query("SELECT * FROM shows WHERE id_imdb == :imdbId")
  override suspend fun getById(imdbId: String): Show?

  @Query("DELETE FROM shows where id_tmdb == :tmdbId")
  override suspend fun deleteById(tmdbId: Long)

  @Transaction
  override suspend fun upsert(shows: List<Show>) {
    val result = insert(shows)

    val updateList = mutableListOf<Show>()
    result.forEachIndexed { index, id ->
      if (id == -1L && shows[index].updatedAt > 0) updateList.add(shows[index])
    }

    if (updateList.isNotEmpty()) update(updateList)
  }
}
