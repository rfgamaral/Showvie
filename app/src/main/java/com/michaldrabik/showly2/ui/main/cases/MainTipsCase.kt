package com.michaldrabik.showly2.ui.main.cases

import android.content.SharedPreferences
import androidx.core.content.edit
import com.michaldrabik.showly2.BuildConfig
import com.michaldrabik.ui_model.Tip
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import javax.inject.Named

@ViewModelScoped
class MainTipsCase @Inject constructor(
  @Named("tipsPreferences") private val sharedPreferences: SharedPreferences,
) {

  fun isTipShown(tip: Tip) = sharedPreferences.getBoolean(tip.name, BuildConfig.DEBUG)

  fun setTipShown(tip: Tip) {
    sharedPreferences.edit { putBoolean(tip.name, true) }
  }
}
