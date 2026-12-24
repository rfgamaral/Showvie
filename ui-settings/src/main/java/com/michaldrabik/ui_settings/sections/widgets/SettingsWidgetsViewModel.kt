package com.michaldrabik.ui_settings.sections.widgets

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_model.WidgetTheme
import com.michaldrabik.ui_settings.sections.widgets.cases.SettingsWidgetsMainCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsWidgetsViewModel @Inject constructor(
  private val mainCase: SettingsWidgetsMainCase,
  @ApplicationContext private val context: Context,
) : ViewModel() {

  private val settingsState = MutableStateFlow(SettingsWidgetsUiState())
  val uiState = settingsState.asStateFlow()

  fun loadSettings() {
    viewModelScope.launch {
      settingsState.value = mainCase.getSettings()
    }
  }

  fun setTheme(theme: WidgetTheme) = updateSettings { mainCase.setTheme(theme) }

  fun setTransparency(transparency: Int) = updateSettings { mainCase.setTransparency(transparency) }

  fun enableWidgetsTitles(enable: Boolean) = updateSettings { mainCase.enableWidgetsTitles(enable) }

  private fun updateSettings(update: suspend () -> Unit) {
    viewModelScope.launch {
      update()
      (context as WidgetsProvider).requestAllWidgetsUpdate()
      settingsState.value = mainCase.getSettings()
    }
  }
}
