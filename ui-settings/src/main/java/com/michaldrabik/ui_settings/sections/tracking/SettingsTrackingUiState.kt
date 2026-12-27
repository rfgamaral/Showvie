package com.michaldrabik.ui_settings.sections.tracking

import com.michaldrabik.ui_model.ProgressDateSelectionType
import com.michaldrabik.ui_model.ProgressNextEpisodeType
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.WatchlistAddition

data class SettingsTrackingUiState(
  val quickRatings: Set<RatingType>,
  val ratingReminders: Set<RatingType>,
  val dateSelectionType: ProgressDateSelectionType,
  val watchlistAddition: WatchlistAddition,
  val nextEpisodeType: ProgressNextEpisodeType,
  val upcomingDays: Long,
)
