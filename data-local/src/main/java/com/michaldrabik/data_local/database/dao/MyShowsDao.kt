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

private const val FIRST_PLAY =
  "LEFT JOIN mdblist_sync_log first_play ON first_play.bucket = '${MdbListSyncLog.FIRST_SHOW_WATCH}' AND first_play.id = shows.id_tmdb"

private const val SHOW =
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
    "shows.aired_episodes"

private const val MY_SHOWS =
  "$SHOW, shows_my_shows.last_watched_at AS updated_at, shows_my_shows.created_at " +
    "FROM shows INNER JOIN shows_my_shows USING(id_tmdb)"

@Dao
interface MyShowsDao : MyShowsLocalDataSource {

  @Query(MY_SHOWS)
  override suspend fun getAll(): List<Show>

  @Query(
    "$SHOW, COALESCE(watched.last_watch, 0) AS updated_at, " +
      "COALESCE(MIN(watched.first_watch, first_play.version), watched.first_watch, first_play.version, 0) AS created_at " +
      "FROM (SELECT id_show_tmdb, MIN(last_watched_at) AS first_watch, MAX(last_watched_at) AS last_watch " +
      "FROM episodes WHERE is_watched = 1 GROUP BY id_show_tmdb) watched " +
      "INNER JOIN shows ON shows.id_tmdb = watched.id_show_tmdb $FIRST_PLAY",
  )
  override suspend fun getHistory(): List<Show>

  @Query(
    "SELECT shows.id_tmdb AS idTmdb, shows.title, shows_my_shows.created_at AS addedAt, " +
      "shows_my_shows.last_watched_at AS lastWatchedAt, first_play.version AS firstWatchedAt " +
      "FROM shows INNER JOIN shows_my_shows USING(id_tmdb) $FIRST_PLAY",
  )
  override suspend fun getForBackup(): List<MyShowsLocalDataSource.Entry>

  @Query("$MY_SHOWS WHERE id_tmdb IN (:ids)")
  override suspend fun getAll(ids: List<Long>): List<Show>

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
