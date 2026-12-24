package com.michaldrabik.ui_model

import java.util.Locale

data class Ratings(
  val tmdb: Value? = null,
  val score: Value? = null,
  val imdb: Value? = null,
  val metascore: Value? = null,
  val rottenTomatoes: Value? = null,
  val mdbListId: String? = null,
  val isHidden: Boolean = false,
  val isTapToReveal: Boolean = false,
) {

  companion object {
    fun fromTmdb(
      average: Float,
      votes: Long,
    ): Ratings {
      if (votes <= 0) return Ratings()
      return Ratings(tmdb = Value(String.format(Locale.ENGLISH, "%.1f", average), false))
    }
  }

  fun isAnyLoading() =
    score?.isLoading == true ||
      tmdb?.isLoading == true ||
      imdb?.isLoading == true ||
      metascore?.isLoading == true ||
      rottenTomatoes?.isLoading == true

  data class Value(
    val value: String?,
    val isLoading: Boolean,
  )
}
