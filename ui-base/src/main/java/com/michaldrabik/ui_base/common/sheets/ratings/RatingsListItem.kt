package com.michaldrabik.ui_base.common.sheets.ratings

import android.os.Parcelable
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import kotlinx.parcelize.Parcelize

@Parcelize
data class RatingsListItem(
  val prompt: RatingPrompt,
  val rating: Float = 0F,
  val comment: String = "",
  val spoiler: Boolean = false,
  val expanded: Boolean = false,
) : Parcelable {
  val hasComment get() = comment.isNotBlank() && prompt.type != RatingType.SEASON
}
