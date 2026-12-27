package com.michaldrabik.ui_settings

import android.os.Bundle
import android.view.View
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import com.michaldrabik.common.Mode
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_settings.databinding.FragmentSettingsBinding
import com.michaldrabik.ui_settings.sections.spoilers.SettingsSpoilersFragment
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.BACKUP
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.DEVELOPER
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.GENERAL
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.MDBLIST
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.MISC
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.NOTIFICATIONS
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.SPOILERS
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.TRACKING
import com.michaldrabik.ui_settings.views.SettingsFiltersView.SettingsFilter.WIDGETS
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsFragment : BaseFragment<SettingsViewModel>(R.layout.fragment_settings) {

  companion object {
    const val REQUEST_SETTINGS = "REQUEST_SETTINGS"
  }

  override val viewModel by viewModels<SettingsViewModel>()
  private val binding by viewBinding(FragmentSettingsBinding::bind)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setFragmentResultListener(REQUEST_SETTINGS) { _, _ ->
      childFragmentManager.fragments.forEach { fragment ->
        (fragment as? SettingsSpoilersFragment)?.refreshSettings()
      }
    }
  }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    hideNavigation(animate = false)
    setupView()
    setupInsets()

    launchAndRepeatStarted(
      { viewModel.messageFlow.collect { showSnack(it) } },
      { viewModel.uiState.collect { render(it) } },
    )
  }

  private fun setupView() {
    with(binding) {
      settingsToolbar.setOnClickListener { activity?.onBackPressed() }
      settingsFilters.setNotificationsVisible(Mode.SHOWS in trackingMode.tabs)
      settingsFilters.onFilterChanged = viewModel::setFilter
    }
  }

  private fun setupInsets() {
    binding.settingsRoot.doOnApplyWindowInsets { view, insets, padding, _ ->
      val inset = insets.getInsets(WindowInsetsCompat.Type.systemBars())
      view.updatePadding(
        top = padding.top + inset.top,
        bottom = padding.bottom + inset.bottom,
      )
    }
  }

  private fun render(uiState: SettingsUiState) {
    uiState.run {
      binding.settingsFilters.setDeveloperVisible(isDeveloperVisible)
      renderFiltered(filter, isDeveloperVisible)
    }
  }

  private fun renderFiltered(
    filter: SettingsFilter?,
    isDeveloperVisible: Boolean,
  ) {
    with(binding) {
      settingsCategoryMdbList.visibleIf(filter == MDBLIST || filter == null)
      settingsCategoryGeneral.visibleIf(filter == GENERAL || filter == null)
      settingsCategoryTracking.visibleIf(filter == TRACKING || filter == null)
      settingsCategoryNotifications.visibleIf(
        Mode.SHOWS in trackingMode.tabs && (filter == NOTIFICATIONS || filter == null),
      )
      settingsCategorySpoilers.visibleIf(filter == SPOILERS || filter == null)
      settingsCategoryWidgets.visibleIf(filter == WIDGETS || filter == null)
      settingsCategoryBackup.visibleIf(filter == BACKUP || filter == null)
      settingsCategoryDeveloper.visibleIf(isDeveloperVisible && (filter == DEVELOPER || filter == null))
      settingsCategoryMisc.visibleIf(filter == MISC || filter == null)
    }
  }
}
