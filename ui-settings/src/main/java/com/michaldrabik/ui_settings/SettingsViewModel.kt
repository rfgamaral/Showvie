package com.michaldrabik.ui_settings

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

@HiltViewModel
class SettingsViewModel @Inject constructor(
  @Named("miscPreferences") private val miscPreferences: SharedPreferences,
  @Named("isDevelopment") isDevelopment: Boolean,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  companion object {
    private const val DEVELOPER_VISIBLE = "DEVELOPER_VISIBLE"
    private const val DEVELOPER_CLICKS = 7
  }

  private val filterState = MutableStateFlow<SettingsFilter?>(null)
  private val developerState = MutableStateFlow(miscPreferences.getBoolean(DEVELOPER_VISIBLE, isDevelopment))
  private var versionClicks = 0

  fun setFilter(filter: SettingsFilter?) {
    filterState.value = filter
  }

  fun onVersionClick(): Int {
    if (developerState.value) return 0
    versionClicks++
    val clicksLeft = DEVELOPER_CLICKS - versionClicks
    if (clicksLeft == 0) setDeveloperVisible(true)
    return clicksLeft
  }

  fun hideDeveloper() = setDeveloperVisible(false)

  private fun setDeveloperVisible(visible: Boolean) {
    versionClicks = 0
    miscPreferences.edit { putBoolean(DEVELOPER_VISIBLE, visible) }
    developerState.value = visible
    viewModelScope.launch {
      val message = if (visible) R.string.textSettingsDeveloperShown else R.string.textSettingsDeveloperHidden
      messageChannel.send(MessageEvent.Info(message))
    }
  }

  val uiState = combine(
    filterState,
    developerState,
  ) { s1, s2 ->
    SettingsUiState(
      filter = s1,
      isDeveloperVisible = s2,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = SettingsUiState(isDeveloperVisible = developerState.value),
  )
}
