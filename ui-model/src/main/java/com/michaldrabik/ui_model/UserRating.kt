package com.michaldrabik.ui_model

import com.michaldrabik.common.extensions.nowUtc
import java.time.ZonedDateTime

data class UserRating(
  val idTmdb: IdTmdb,
  val rating: Float,
  val ratedAt: ZonedDateTime,
) {
  companion object {
    val EMPTY = UserRating(IdTmdb(-1), 0F, nowUtc())
  }
}

fun Float?.ratingText() = this?.toString()?.removeSuffix(".0").orEmpty()
