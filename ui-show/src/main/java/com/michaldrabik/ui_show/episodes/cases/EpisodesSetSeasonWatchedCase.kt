package com.michaldrabik.ui_show.episodes.cases

import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.common.sheets.ratings.QuickRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.SeasonBundle
import com.michaldrabik.ui_model.Show
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject

@ViewModelScoped
class EpisodesSetSeasonWatchedCase @Inject constructor(
  private val episodesManager: EpisodesManager,
  private val storeSeasonsCase: EpisodesStoreSeasonsCase,
  private val quickSyncManager: QuickSyncManager,
  private val session: MdbListSession,
  private val settingsRepository: SettingsRepository,
  private val quickRatings: QuickRatings,
) {

  suspend fun setSeasonWatched(
    show: Show,
    season: Season,
    isChecked: Boolean,
    customDate: ZonedDateTime?,
  ): Result {
    val bundle = SeasonBundle(season, show)
    if (isChecked) {
      withContext(NonCancellable) {
        storeSeasonsCase.storeSeasons(show)
        val added = episodesManager.setSeasonWatched(bundle, customDate)
        quickRatings.ask(RatingType.SEASON, added.map { it.ids.tmdb })
        quickSyncManager.scheduleEpisodes(added.map { it.ids.tmdb.id })
      }
      return Result.SUCCESS
    }
    episodesManager.setSeasonUnwatched(bundle)
    quickSyncManager.clearEpisodes(season.episodes.map { it.ids.tmdb.id })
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
