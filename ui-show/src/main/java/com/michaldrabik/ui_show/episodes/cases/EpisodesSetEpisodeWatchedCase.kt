package com.michaldrabik.ui_show.episodes.cases

import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.common.sheets.ratings.QuickRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.EpisodeBundle
import com.michaldrabik.ui_model.RatingType
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject

@ViewModelScoped
class EpisodesSetEpisodeWatchedCase @Inject constructor(
  private val episodesManager: EpisodesManager,
  private val storeSeasonsCase: EpisodesStoreSeasonsCase,
  private val quickSyncManager: QuickSyncManager,
  private val session: MdbListSession,
  private val settingsRepository: SettingsRepository,
  private val quickRatings: QuickRatings,
) {

  suspend fun setEpisodeWatched(
    episodeBundle: EpisodeBundle,
    isChecked: Boolean,
    customDate: ZonedDateTime?,
  ): Result {
    val id = episodeBundle.episode.ids.tmdb.id
    if (isChecked) {
      withContext(NonCancellable) {
        storeSeasonsCase.storeSeasons(episodeBundle.show)
        episodesManager.setEpisodeWatched(episodeBundle, customDate)
        quickRatings.ask(RatingType.EPISODE, listOf(episodeBundle.episode.ids.tmdb))
        quickSyncManager.scheduleEpisodes(listOf(id))
      }
      return Result.SUCCESS
    }
    episodesManager.setEpisodeUnwatched(episodeBundle)
    quickSyncManager.clearEpisodes(listOf(id))
    return if (session.isAuthorized() && settingsRepository.load().mdbListQuickRemoveEnabled) {
      Result.REMOVE_FROM_MDBLIST
    } else {
      Result.SUCCESS
    }
  }

  enum class Result {
    SUCCESS,
    REMOVE_FROM_MDBLIST,
  }
}
