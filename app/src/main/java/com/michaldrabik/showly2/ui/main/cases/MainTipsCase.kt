package com.michaldrabik.showly2.ui.main.cases

import android.content.SharedPreferences
import androidx.core.content.edit
import com.michaldrabik.ui_model.Tip
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import javax.inject.Named

@ViewModelScoped
class MainTipsCase @Inject constructor(
  @Named("tipsPreferences") private val sharedPreferences: SharedPreferences,
  @Named("isDevelopment") private val isDevelopment: Boolean,
) {

  fun isTipShown(tip: Tip) = sharedPreferences.getBoolean(tip.name, isDevelopment)

  fun setTipShown(tip: Tip) {
    sharedPreferences.edit { putBoolean(tip.name, true) }
  }
}
