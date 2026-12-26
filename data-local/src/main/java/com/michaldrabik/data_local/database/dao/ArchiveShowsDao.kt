@file:Suppress("ktlint:standard:max-line-length")

package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.michaldrabik.data_local.database.model.ArchiveShow
import com.michaldrabik.data_local.database.model.Show
import com.michaldrabik.data_local.sources.ArchiveShowsLocalDataSource

@Dao
interface ArchiveShowsDao : ArchiveShowsLocalDataSource {

  @Query(
    "SELECT " +
      "shows.id_tmdb, " +
      "shows.id_tvdb, " +
      "shows.id_imdb, " +
      "shows.title, " +
      "shows.year, " +
      "shows.overview, " +
      "shows.first_aired, " +
      "shows.runtime, " +
      "shows.certification, " +
      "shows.network, " +
      "shows.country, " +
      "shows.trailer, " +
      "shows.homepage, " +
      "shows.status, " +
      "shows.rating, " +
      "shows.votes, " +
      "shows.genres, " +
      "shows.aired_episodes, " +
      "shows_archive.updated_at, " +
      "shows_archive.created_at " +
      "FROM shows " +
      "INNER JOIN shows_archive USING(id_tmdb)",
  )
  override suspend fun getAll(): List<Show>

  @Query(
    "SELECT shows.* FROM shows INNER JOIN shows_archive USING(id_tmdb) " +
      "WHERE shows.id_tmdb IN (SELECT id_show_tmdb FROM episodes WHERE is_watched = 1)",
  )
  override suspend fun getDropped(): List<Show>

  @Query(
    "SELECT " +
      "shows.id_tmdb, " +
      "shows.id_tvdb, " +
      "shows.id_imdb, " +
      "shows.title, " +
      "shows.year, " +
      "shows.overview, " +
      "shows.first_aired, " +
      "shows.runtime, " +
      "shows.certification, " +
      "shows.network, " +
      "shows.country, " +
      "shows.trailer, " +
      "shows.homepage, " +
      "shows.status, " +
      "shows.rating, " +
      "shows.votes, " +
      "shows.genres, " +
      "shows.aired_episodes, " +
      "shows_archive.updated_at, " +
      "shows_archive.created_at " +
      "FROM shows " +
      "INNER JOIN shows_archive USING(id_tmdb) WHERE id_tmdb IN (:ids)",
  )
  override suspend fun getAll(ids: List<Long>): List<Show>

  @Query("SELECT shows.id_tmdb FROM shows INNER JOIN shows_archive USING(id_tmdb)")
  override suspend fun getAllTmdbIds(): List<Long>

  @Query("SELECT shows.* FROM shows INNER JOIN shows_archive USING(id_tmdb) WHERE id_tmdb == :tmdbId")
  override suspend fun getById(tmdbId: Long): Show?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  override suspend fun insert(show: ArchiveShow)

  @Query("DELETE FROM shows_archive WHERE id_tmdb == :tmdbId")
  override suspend fun deleteById(tmdbId: Long)
}
