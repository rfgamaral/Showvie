package com.michaldrabik.ui_settings.helpers

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
import com.michaldrabik.ui_settings.R

enum class AppTheme(
  val code: Int,
  @StringRes val displayName: Int,
) {
  SYSTEM(MODE_NIGHT_FOLLOW_SYSTEM, R.string.textThemeSystem),
  LIGHT(MODE_NIGHT_NO, R.string.textThemeLight),
  DARK(MODE_NIGHT_YES, R.string.textThemeDark),
  ;

  fun applyTo(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val mode = when (this) {
        SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        LIGHT -> UiModeManager.MODE_NIGHT_NO
        DARK -> UiModeManager.MODE_NIGHT_YES
      }
      context.getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
    } else {
      AppCompatDelegate.setDefaultNightMode(code)
    }
  }

  companion object {
    fun fromCode(code: Int) = entries.firstOrNull { it.code == code } ?: SYSTEM
  }
}
