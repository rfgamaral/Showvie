package com.michaldrabik.ui_show.episodes.cases

import com.michaldrabik.ui_base.common.shows.ShowMembershipCase
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_show.sections.seasons.helpers.SeasonsCache
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class EpisodesStoreSeasonsCase @Inject constructor(
  private val membership: ShowMembershipCase,
  private val seasonsCache: SeasonsCache,
) {

  suspend fun storeSeasons(show: Show) {
    if (membership.isMyShows(show)) return
    val seasons = seasonsCache.loadSeasons(show.ids.tmdb).orEmpty()
    membership.storeSeasons(show, seasons.map { it.season })
  }
}
