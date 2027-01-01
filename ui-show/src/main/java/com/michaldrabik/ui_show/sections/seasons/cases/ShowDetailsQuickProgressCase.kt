package com.michaldrabik.ui_show.sections.seasons.cases

import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.EpisodeBundle
import com.michaldrabik.ui_model.SeasonBundle
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_show.episodes.cases.EpisodesStoreSeasonsCase
import com.michaldrabik.ui_show.quicksetup.QuickSetupListItem
import com.michaldrabik.ui_show.sections.seasons.recycler.SeasonListItem
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject

@ViewModelScoped
class ShowDetailsQuickProgressCase @Inject constructor(
  private val episodesManager: EpisodesManager,
  private val storeSeasonsCase: EpisodesStoreSeasonsCase,
  private val quickSyncManager: QuickSyncManager,
) {

  suspend fun setQuickProgress(
    selectedItem: QuickSetupListItem,
    seasonsItems: List<SeasonListItem>,
    show: Show,
    customDate: ZonedDateTime?,
  ) = withContext(NonCancellable) {
    val watched = episodesManager.getWatchedEpisodesIds(show).toSet()
    val seasons = seasonsItems.map { it.season }.filterNot { it.isSpecial() }
    val selected = selectedItem.season.number
    val current = seasons.find { it.number == selected } ?: return@withContext
    val remaining = seasons.flatMap { it.episodes }.filter {
      it.season > selected || (it.season == selected && it.number > selectedItem.episode.number)
    }
    val removed = remaining.map { it.ids.tmdb.id }.filter { it in watched }
    if (removed.isNotEmpty()) {
      episodesManager.clearWatched(show.ids.tmdb, removed.toSet())
      quickSyncManager.clearEpisodes(removed)
      quickSyncManager.scheduleUnwatched(removed)
    }
    storeSeasonsCase.storeSeasons(show)
    val added = mutableListOf<Long>()
    for (season in seasons.filter { it.number < selected }) {
      val episodes = episodesManager.setSeasonWatched(SeasonBundle(season, show), customDate)
      added += episodes.map { it.ids.tmdb.id }
    }
    for (episode in current.episodes) {
      if (episode.number > selectedItem.episode.number || episode.ids.tmdb.id in watched) continue
      episodesManager.setEpisodeWatched(EpisodeBundle(episode, current, show), customDate)
      added += episode.ids.tmdb.id
    }
    quickSyncManager.scheduleEpisodes(added)
  }
}
