package com.michaldrabik.ui_settings.sections.tracking

import androidx.lifecycle.ViewModel
import com.michaldrabik.ui_model.ProgressDateSelectionType
import com.michaldrabik.ui_model.ProgressNextEpisodeType
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.WatchlistAddition
import com.michaldrabik.ui_settings.sections.tracking.cases.SettingsTrackingMainCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsTrackingViewModel @Inject constructor(
  private val mainCase: SettingsTrackingMainCase,
) : ViewModel() {

  private val settingsState = MutableStateFlow(mainCase.getSettings())
  val uiState = settingsState.asStateFlow()

  fun loadSettings() {
    settingsState.value = mainCase.getSettings()
  }

  fun setQuickRatings(types: Set<RatingType>) = updateSettings { mainCase.setQuickRatings(types) }

  fun setRatingReminders(types: Set<RatingType>) = updateSettings { mainCase.setRatingReminders(types) }

  fun setDateSelectionType(type: ProgressDateSelectionType) = updateSettings { mainCase.setDateSelectionType(type) }

  fun setWatchlistAddition(value: WatchlistAddition) = updateSettings { mainCase.setWatchlistAddition(value) }

  fun setProgressType(type: ProgressNextEpisodeType) = updateSettings { mainCase.setProgressType(type) }

  fun setProgressUpcomingDays(days: Long) = updateSettings { mainCase.setProgressUpcomingDays(days) }

  private fun updateSettings(update: () -> Unit) {
    update()
    loadSettings()
  }
}
