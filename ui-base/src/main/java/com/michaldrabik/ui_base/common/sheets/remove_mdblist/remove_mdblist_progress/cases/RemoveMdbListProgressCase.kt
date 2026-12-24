package com.michaldrabik.ui_base.common.sheets.remove_mdblist.remove_mdblist_progress.cases

import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet.Mode
import com.michaldrabik.ui_model.IdTmdb
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class RemoveMdbListProgressCase @Inject constructor(
  private val remoteSource: MdbListApi,
  private val episodesManager: EpisodesManager,
) {

  suspend fun removeMdbListProgress(
    tmdbIds: List<IdTmdb>,
    mode: Mode,
  ) {
    val items = tmdbIds.map { SyncRequest.Change(TmdbId(it.id)) }

    val request = when (mode) {
      Mode.SHOW -> SyncRequest(shows = items)
      Mode.MOVIE -> SyncRequest(movies = items)
      Mode.EPISODE -> SyncRequest(episodes = items)
    }

    remoteSource.postDeleteProgress(request)
    if (mode == Mode.SHOW) {
      tmdbIds.forEach { episodesManager.clearWatched(it) }
    }
  }
}
