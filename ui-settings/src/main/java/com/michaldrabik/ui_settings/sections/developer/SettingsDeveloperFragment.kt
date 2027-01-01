package com.michaldrabik.ui_settings.sections.developer

import android.os.Bundle
import android.view.View
import androidx.fragment.app.viewModels
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.SettingsViewModel
import com.michaldrabik.ui_settings.databinding.FragmentSettingsDeveloperBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsDeveloperFragment : BaseFragment<SettingsDeveloperViewModel>(R.layout.fragment_settings_developer) {

  companion object {
    const val REQUEST_ONBOARDING = "requestOnboarding"
    const val REQUEST_WHATS_NEW = "requestWhatsNew"
  }

  private val parentViewModel by viewModels<SettingsViewModel>({ requireParentFragment() })
  override val viewModel by viewModels<SettingsDeveloperViewModel>()
  private val binding by viewBinding(FragmentSettingsDeveloperBinding::bind)

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
    launchAndRepeatStarted(
      { viewModel.messageFlow.collect { showSnack(it) } },
    )
  }

  private fun setupView() {
    with(binding) {
      settingsDeveloperOnboarding.onClick {
        requireActivity().supportFragmentManager.setFragmentResult(REQUEST_ONBOARDING, Bundle.EMPTY)
      }
      settingsDeveloperWhatsNew.onClick {
        requireActivity().supportFragmentManager.setFragmentResult(REQUEST_WHATS_NEW, Bundle.EMPTY)
      }
      settingsDeveloperShowTips.onClick { viewModel.showTips() }
      settingsDeveloperHideTips.onClick { viewModel.hideTips() }
      settingsDeveloperHide.onClick { parentViewModel.hideDeveloper() }
    }
  }
}
