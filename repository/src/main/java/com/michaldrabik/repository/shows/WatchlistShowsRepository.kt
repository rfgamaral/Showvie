package com.michaldrabik.repository.shows

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type.SHOW_WATCHLIST
import com.michaldrabik.data_local.database.model.WatchlistShow
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.ui_model.IdTmdb
import javax.inject.Inject

class WatchlistShowsRepository @Inject constructor(
  private val localSource: LocalDataSource,
  private val transactions: TransactionsProvider,
  private val mappers: Mappers,
) {

  suspend fun loadAll() =
    localSource.watchlistShows
      .getAll()
      .map { mappers.show.fromDatabase(it) }

  suspend fun loadAllIds() = localSource.watchlistShows.getAllTmdbIds()

  suspend fun load(id: IdTmdb) =
    localSource.watchlistShows.getById(id.id)?.let {
      mappers.show.fromDatabase(it)
    }

  suspend fun insert(
    id: IdTmdb,
    addedAt: Long = nowUtcMillis(),
  ) {
    val dbShow = WatchlistShow.fromTmdbId(id.id, addedAt)
    with(localSource) {
      transactions.withTransaction {
        watchlistShows.insert(dbShow)
        archiveShows.deleteById(id.id)
      }
    }
  }

  suspend fun delete(id: IdTmdb) {
    transactions.withTransaction {
      localSource.watchlistShows.deleteById(id.id)
      localSource.mdbListSyncQueue.deleteAll(listOf(id.id), SHOW_WATCHLIST)
    }
  }

  suspend fun exists(id: IdTmdb) = localSource.watchlistShows.checkExists(id.id)
}
