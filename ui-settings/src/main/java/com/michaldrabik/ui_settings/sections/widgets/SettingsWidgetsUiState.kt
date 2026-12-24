package com.michaldrabik.ui_settings.sections.widgets

import com.michaldrabik.ui_model.WidgetTheme

data class SettingsWidgetsUiState(
  val theme: WidgetTheme = WidgetTheme.SYSTEM,
  val transparency: Int = 0,
  val showLabel: Boolean = true,
)
