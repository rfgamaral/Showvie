package com.michaldrabik.ui_base.common

interface WidgetsProvider {
  fun requestShowsWidgetsUpdate()

  fun requestMoviesWidgetsUpdate()

  fun requestAllWidgetsUpdate() {
    requestShowsWidgetsUpdate()
    requestMoviesWidgetsUpdate()
  }
}
