package com.michaldrabik.ui_settings.sections.tracking.cases

import com.michaldrabik.repository.settings.SettingsRatingsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.ProgressDateSelectionType
import com.michaldrabik.ui_model.ProgressNextEpisodeType
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.WatchlistAddition
import com.michaldrabik.ui_settings.sections.tracking.SettingsTrackingUiState
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class SettingsTrackingMainCase @Inject constructor(
  private val settingsRepository: SettingsRepository,
  private val ratingsRepository: SettingsRatingsRepository,
) {

  fun getSettings() =
    SettingsTrackingUiState(
      quickRatings = ratingsRepository.quickRatings,
      ratingReminders = ratingsRepository.reminders,
      dateSelectionType = settingsRepository.progressDateSelectionType,
      watchlistAddition = settingsRepository.watchlistAddition,
      nextEpisodeType = settingsRepository.progressNextEpisodeType,
      upcomingDays = settingsRepository.progressUpcomingDays,
    )

  fun setQuickRatings(types: Set<RatingType>) {
    ratingsRepository.quickRatings = types
  }

  fun setRatingReminders(types: Set<RatingType>) {
    ratingsRepository.reminders = types
  }

  fun setDateSelectionType(type: ProgressDateSelectionType) {
    settingsRepository.progressDateSelectionType = type
  }

  fun setWatchlistAddition(value: WatchlistAddition) {
    settingsRepository.watchlistAddition = value
  }

  fun setProgressType(type: ProgressNextEpisodeType) {
    settingsRepository.progressNextEpisodeType = type
  }

  fun setProgressUpcomingDays(days: Long) {
    settingsRepository.progressUpcomingDays = days
    if (days == 0L) {
      settingsRepository.filters.progressShowsUpcoming = false
    }
  }
}
