package com.michaldrabik.ui_progress.progress.cases

import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem.Filters.Filter
import javax.inject.Inject

class ProgressFiltersCase @Inject constructor(
  settingsRepository: SettingsRepository,
) {

  private val filters = settingsRepository.filters

  var active: Filter?
    get() = when {
      filters.progressShowsUpcoming -> Filter.UPCOMING
      filters.progressShowsOnHold -> Filter.ON_HOLD
      filters.progressShowsDropped -> Filter.DROPPED
      else -> null
    }
    set(value) {
      filters.progressShowsUpcoming = value == Filter.UPCOMING
      filters.progressShowsOnHold = value == Filter.ON_HOLD
      filters.progressShowsDropped = value == Filter.DROPPED
    }
}
