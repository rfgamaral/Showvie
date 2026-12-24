package com.michaldrabik.ui_settings.sections.widgets.cases

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.WidgetTheme
import com.michaldrabik.ui_settings.sections.widgets.SettingsWidgetsUiState
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.withContext
import javax.inject.Inject

@ViewModelScoped
class SettingsWidgetsMainCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val settingsRepository: SettingsRepository,
) {

  suspend fun getSettings(): SettingsWidgetsUiState =
    withContext(dispatchers.IO) {
      SettingsWidgetsUiState(
        theme = settingsRepository.widgets.widgetsTheme,
        transparency = settingsRepository.widgets.widgetsTransparency,
        showLabel = settingsRepository.load().widgetsShowLabel,
      )
    }

  fun setTheme(theme: WidgetTheme) {
    settingsRepository.widgets.widgetsTheme = theme
  }

  fun setTransparency(transparency: Int) {
    settingsRepository.widgets.widgetsTransparency = transparency
  }

  suspend fun enableWidgetsTitles(enable: Boolean) {
    settingsRepository.update(settingsRepository.load().copy(widgetsShowLabel = enable))
  }
}
