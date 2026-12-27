package com.michaldrabik.ui_settings.sections.general

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.Config
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.ui_base.common.AppCountry
import com.michaldrabik.ui_base.dates.AppDateFormat
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.combine
import com.michaldrabik.ui_model.Settings
import com.michaldrabik.ui_settings.helpers.AppLanguage
import com.michaldrabik.ui_settings.helpers.AppTheme
import com.michaldrabik.ui_settings.sections.general.cases.SettingsGeneralMainCase
import com.michaldrabik.ui_settings.sections.general.cases.SettingsGeneralStreamingsCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsGeneralViewModel @Inject constructor(
  private val mainCase: SettingsGeneralMainCase,
  private val streamingsCase: SettingsGeneralStreamingsCase,
) : ViewModel() {

  private val settingsState = MutableStateFlow<Settings?>(null)
  private val languageState = MutableStateFlow(AppLanguage.ENGLISH)
  private val countryState = MutableStateFlow<AppCountry?>(null)
  private val themeState = MutableStateFlow(mainCase.getTheme())
  private val dateFormatState = MutableStateFlow<AppDateFormat?>(null)
  private val trackingModeState = MutableStateFlow(mainCase.getTrackingMode())
  private val streamingsEnabledState = MutableStateFlow(true)
  private val restartAppState = MutableStateFlow(false)
  private val tabletsColumnsState = MutableStateFlow(Config.DEFAULT_LISTS_GRID_SPAN)

  fun loadSettings() {
    viewModelScope.launch {
      refreshSettings()
    }
  }

  private suspend fun refreshSettings(restartApp: Boolean = false) {
    settingsState.value = mainCase.getSettings()
    languageState.value = mainCase.getLanguage()
    countryState.value = mainCase.getCountry()
    dateFormatState.value = mainCase.getDateFormat()
    trackingModeState.value = mainCase.getTrackingMode()
    streamingsEnabledState.value = mainCase.isStreamingsEnabled()
    tabletsColumnsState.value = mainCase.getTabletsColumns()
    restartAppState.value = restartApp
  }

  fun setRecentShowsAmount(amount: Int) {
    viewModelScope.launch {
      mainCase.setRecentShowsAmount(amount)
      refreshSettings()
    }
  }

  fun enableSpecialSeasons(enable: Boolean) {
    viewModelScope.launch {
      mainCase.enableSpecialSeasons(enable)
      refreshSettings()
    }
  }

  fun setTrackingMode(mode: TrackingMode) {
    viewModelScope.launch {
      mainCase.setTrackingMode(mode)
      delay(300)
      refreshSettings(restartApp = true)
    }
  }

  fun enableStreamings(enable: Boolean) {
    viewModelScope.launch {
      mainCase.enableStreamings(enable)
      refreshSettings()
    }
  }

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch {
      mainCase.setLanguage(language)
      val locales = LocaleListCompat.forLanguageTags(language.code)
      AppCompatDelegate.setApplicationLocales(locales)
    }
  }

  fun setTabletColumns(columns: Int) {
    viewModelScope.launch {
      mainCase.setTabletsColumns(columns)
      refreshSettings()
    }
  }

  fun setCountry(country: AppCountry) {
    viewModelScope.launch {
      mainCase.setCountry(country)
      streamingsCase.deleteCache()
      refreshSettings()
    }
  }

  fun setTheme(
    theme: AppTheme,
    context: Context,
  ) {
    mainCase.setTheme(theme)
    themeState.value = theme
    theme.applyTo(context)
  }

  fun setDateFormat(
    format: AppDateFormat,
    context: Context,
  ) {
    viewModelScope.launch {
      mainCase.setDateFormat(format, context)
      refreshSettings()
    }
  }

  val uiState = combine(
    settingsState,
    languageState,
    countryState,
    dateFormatState,
    trackingModeState,
    streamingsEnabledState,
    restartAppState,
    tabletsColumnsState,
  ) { s1, s2, s3, s4, s5, s6, s7, s8 ->
    SettingsGeneralUiState(
      settings = s1,
      language = s2,
      country = s3,
      dateFormat = s4,
      tracking = s5,
      streamingsEnabled = s6,
      restartApp = s7,
      tabletColumns = s8,
    )
  }.combine(themeState) { state, theme ->
    state.copy(theme = theme)
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = SettingsGeneralUiState(),
  )
}
