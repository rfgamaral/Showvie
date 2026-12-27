package com.michaldrabik.ui_settings.sections.general

import com.michaldrabik.common.Config
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.ui_base.common.AppCountry
import com.michaldrabik.ui_base.dates.AppDateFormat
import com.michaldrabik.ui_model.Settings
import com.michaldrabik.ui_settings.helpers.AppLanguage
import com.michaldrabik.ui_settings.helpers.AppTheme

data class SettingsGeneralUiState(
  val settings: Settings? = null,
  val language: AppLanguage = AppLanguage.ENGLISH,
  val country: AppCountry? = null,
  val theme: AppTheme = AppTheme.SYSTEM,
  val dateFormat: AppDateFormat? = null,
  val tracking: TrackingMode = TrackingMode.SHOWS_FIRST,
  val newsEnabled: Boolean = false,
  val streamingsEnabled: Boolean = true,
  val restartApp: Boolean = false,
  val tabletColumns: Int = Config.DEFAULT_LISTS_GRID_SPAN,
)
