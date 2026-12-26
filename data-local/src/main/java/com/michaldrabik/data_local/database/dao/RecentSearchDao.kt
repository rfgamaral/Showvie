package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.michaldrabik.data_local.database.model.RecentSearch
import com.michaldrabik.data_local.sources.RecentSearchLocalDataSource

private const val LATEST_IDS = "SELECT MAX(id) FROM recent_searches GROUP BY text"

@Dao
interface RecentSearchDao : RecentSearchLocalDataSource {

  @Query("SELECT * FROM recent_searches WHERE id IN ($LATEST_IDS) ORDER BY created_at DESC, id DESC LIMIT :limit")
  override suspend fun getAll(limit: Int): List<RecentSearch>

  @Transaction
  override suspend fun upsert(searches: List<RecentSearch>) {
    insert(searches)
    deleteDuplicates()
  }

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(searches: List<RecentSearch>)

  @Query("DELETE FROM recent_searches WHERE id NOT IN ($LATEST_IDS)")
  suspend fun deleteDuplicates()

  @Query("DELETE FROM recent_searches")
  override suspend fun deleteAll()
}
