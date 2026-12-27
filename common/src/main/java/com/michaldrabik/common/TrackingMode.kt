package com.michaldrabik.common

import com.michaldrabik.common.Mode.MOVIES
import com.michaldrabik.common.Mode.SHOWS

enum class TrackingMode(
  val tabs: List<Mode>,
) {
  SHOWS_FIRST(listOf(SHOWS, MOVIES)),
  MOVIES_FIRST(listOf(MOVIES, SHOWS)),
  SHOWS_ONLY(listOf(SHOWS)),
  MOVIES_ONLY(listOf(MOVIES)),
  ;

  val first get() = tabs.first()
  val both get() = tabs.size == 2
}
