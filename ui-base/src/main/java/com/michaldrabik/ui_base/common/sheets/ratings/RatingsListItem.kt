package com.michaldrabik.ui_base.common.sheets.ratings

import com.michaldrabik.ui_model.RatingPrompt

data class RatingsListItem(
  val prompt: RatingPrompt,
  val rating: Float = 0F,
)
