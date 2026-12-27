package com.michaldrabik.ui_settings.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import androidx.core.view.children
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_settings.databinding.ViewSettingsFiltersBinding
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.BACKUP
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.DEVELOPER
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.GENERAL
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.MDBLIST
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.MISC
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.NOTIFICATIONS
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.SPOILERS
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.TRACKING
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.WIDGETS

class SettingsFiltersView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewSettingsFiltersBinding.inflate(LayoutInflater.from(context), this)

  var onFilterChanged: ((SettingsFilter?) -> Unit)? = null

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    with(binding) {
      chipsGroup.setOnCheckedStateChangeListener { _, checkedIds ->
        val filter = when (checkedIds.firstOrNull()) {
          mdbListChip.id -> MDBLIST
          generalChip.id -> GENERAL
          trackingChip.id -> TRACKING
          notificationsChip.id -> NOTIFICATIONS
          spoilersChip.id -> SPOILERS
          widgetsChip.id -> WIDGETS
          backupChip.id -> BACKUP
          developerChip.id -> DEVELOPER
          miscChip.id -> MISC
          else -> null
        }
        onFilterChanged?.invoke(filter)
      }
    }
  }

  fun setNotificationsVisible(visible: Boolean) = binding.notificationsChip.visibleIf(visible)

  fun setDeveloperVisible(visible: Boolean) {
    with(binding.developerChip) {
      visibleIf(visible)
      if (!visible) isChecked = false
    }
  }

  override fun setEnabled(enabled: Boolean) {
    binding.chipsGroup.children.forEach { it.isEnabled = enabled }
  }

  enum class SettingsFilter {
    MDBLIST,
    GENERAL,
    TRACKING,
    NOTIFICATIONS,
    SPOILERS,
    WIDGETS,
    BACKUP,
    DEVELOPER,
    MISC,
  }
}
