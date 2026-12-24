package com.michaldrabik.ui_base.common.sheets.remove_mdblist.remove_mdblist_watchlist.cases

import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet.Mode
import com.michaldrabik.ui_model.IdTmdb
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class RemoveMdbListWatchlistCase @Inject constructor(
  private val remoteSource: MdbListApi,
) {

  suspend fun removeMdbListWatchlist(
    tmdbIds: List<IdTmdb>,
    mode: Mode,
  ) {
    val items = tmdbIds.map { SyncRequest.Change(TmdbId(it.id)) }

    val request = when (mode) {
      Mode.SHOW -> SyncRequest(shows = items)
      Mode.MOVIE -> SyncRequest(movies = items)
      else -> throw IllegalStateException()
    }

    remoteSource.postDeleteWatchlist(request)
  }
}
