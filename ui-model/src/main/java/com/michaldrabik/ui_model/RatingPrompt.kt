package com.michaldrabik.ui_model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class RatingPrompt(
  val type: RatingType,
  val id: IdTmdb,
  val title: String,
  val posterUrl: String? = null,
  val showId: IdTmdb? = null,
  val seasonNumber: Int? = null,
  val episodeNumber: Int? = null,
  val episodeTitle: String? = null,
) : Parcelable {
  fun matches(other: RatingPrompt) = type == other.type && id == other.id
}
