package com.michaldrabik.ui_settings.sections.developer

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.Tip
import com.michaldrabik.ui_settings.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

@HiltViewModel
class SettingsDeveloperViewModel @Inject constructor(
  @Named("tipsPreferences") private val tipsPreferences: SharedPreferences,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  fun showTips() = setTipsViewed(false, R.string.textSettingsDeveloperTipsShown)

  fun hideTips() = setTipsViewed(true, R.string.textSettingsDeveloperTipsHidden)

  private fun setTipsViewed(
    viewed: Boolean,
    @StringRes messageResId: Int,
  ) {
    tipsPreferences.edit {
      Tip.entries.forEach { putBoolean(it.name, viewed) }
    }
    viewModelScope.launch {
      messageChannel.send(MessageEvent.Info(messageResId))
    }
  }
}
