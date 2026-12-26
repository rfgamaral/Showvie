@file:Suppress("ktlint:standard:max-line-length")

package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MyShow
import com.michaldrabik.data_local.database.model.Show
import com.michaldrabik.data_local.sources.MyShowsLocalDataSource

private const val RECENTLY_ADDED =
  "COALESCE((" +
    "SELECT MIN(CASE WHEN first_play.version < e.last_watched_at THEN first_play.version ELSE e.last_watched_at END) " +
    "FROM episodes e WHERE e.id_show_tmdb = shows.id_tmdb AND e.is_watched = 1" +
    "), shows_my_shows.created_at)"

private const val FROM_MY_SHOWS =
  "FROM shows INNER JOIN shows_my_shows USING(id_tmdb) " +
    "LEFT JOIN mdblist_sync_log first_play ON first_play.bucket = '${MdbListSyncLog.FIRST_SHOW_WATCH}' AND first_play.id = shows.id_tmdb"

private const val MY_SHOWS =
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
    "shows_my_shows.last_watched_at AS updated_at, " +
    "$RECENTLY_ADDED AS created_at $FROM_MY_SHOWS"

@Dao
interface MyShowsDao : MyShowsLocalDataSource {

  @Query(MY_SHOWS)
  override suspend fun getAll(): List<Show>

  @Query(
    "SELECT shows.id_tmdb AS idTmdb, shows.title, shows_my_shows.created_at AS addedAt, " +
      "shows_my_shows.last_watched_at AS lastWatchedAt, first_play.version AS firstWatchedAt $FROM_MY_SHOWS",
  )
  override suspend fun getForBackup(): List<MyShowsLocalDataSource.Entry>

  @Query("$MY_SHOWS WHERE id_tmdb IN (:ids)")
  override suspend fun getAll(ids: List<Long>): List<Show>

  @Query("SELECT shows.* $FROM_MY_SHOWS ORDER BY $RECENTLY_ADDED DESC, shows.id_tmdb DESC LIMIT :limit")
  override suspend fun getAllRecent(limit: Int): List<Show>

  @Query("SELECT shows.id_tmdb FROM shows INNER JOIN shows_my_shows USING(id_tmdb)")
  override suspend fun getAllTmdbIds(): List<Long>

  @Query("SELECT shows.* FROM shows INNER JOIN shows_my_shows USING(id_tmdb) WHERE id_tmdb == :tmdbId")
  override suspend fun getById(tmdbId: Long): Show?

  @Query("UPDATE shows_my_shows SET last_watched_at = :watchedAt WHERE id_tmdb == :tmdbId")
  override suspend fun updateWatchedAt(
    tmdbId: Long,
    watchedAt: Long,
  )

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  override suspend fun insert(shows: List<MyShow>)

  @Query("DELETE FROM shows_my_shows WHERE id_tmdb == :tmdbId")
  override suspend fun deleteById(tmdbId: Long)

  @Query("SELECT EXISTS(SELECT 1 FROM shows_my_shows WHERE id_tmdb = :tmdbId LIMIT 1);")
  override suspend fun checkExists(tmdbId: Long): Boolean
}
