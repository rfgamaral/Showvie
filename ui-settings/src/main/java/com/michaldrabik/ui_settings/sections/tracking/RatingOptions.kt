package com.michaldrabik.ui_settings.sections.tracking

import androidx.annotation.StringRes
import com.michaldrabik.common.Mode
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_settings.R

val TrackingMode.ratingTypes
  get() = tabs.flatMap { mode ->
    when (mode) {
      Mode.MOVIES -> listOf(RatingType.MOVIE)
      Mode.SHOWS -> listOf(RatingType.SHOW, RatingType.SEASON, RatingType.EPISODE)
    }
  }

@get:StringRes
val RatingType.label
  get() = when (this) {
    RatingType.MOVIE -> R.string.textMovies
    RatingType.SHOW -> R.string.textShows
    RatingType.SEASON -> R.string.textSettingsRatingSeasons
    RatingType.EPISODE -> R.string.textSettingsRatingEpisodes
  }
