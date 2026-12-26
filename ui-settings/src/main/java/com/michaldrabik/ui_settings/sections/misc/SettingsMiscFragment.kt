package com.michaldrabik.ui_settings.sections.misc

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.fragment.app.viewModels
import com.google.android.material.snackbar.Snackbar
import com.michaldrabik.common.Config
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.utilities.SnackbarHost
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openWebUrl
import com.michaldrabik.ui_base.utilities.extensions.showInfoSnackbar
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_settings.BuildConfig
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.SettingsViewModel
import com.michaldrabik.ui_settings.databinding.FragmentSettingsMiscBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsMiscFragment : BaseFragment<SettingsMiscViewModel>(R.layout.fragment_settings_misc) {

  private val parentViewModel by viewModels<SettingsViewModel>({ requireParentFragment() })
  override val viewModel by viewModels<SettingsMiscViewModel>()
  private val binding by viewBinding(FragmentSettingsMiscBinding::bind)

  private var countdownSnackbar: Snackbar? = null

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.messageFlow.collect { showSnack(it) } },
      doAfterLaunch = { viewModel.loadSettings() },
    )
  }

  private fun setupView() {
    with(binding) {
      settingsReportBug.onClick { openWebLink(Config.GITHUB_BUG_REPORT_URL) }
      settingsDiscussions.onClick { openWebLink(Config.GITHUB_DISCUSSIONS_URL) }
      settingsContactDeveloper.onClick { contactDeveloper() }
      settingsDeleteCache.onClick { viewModel.deleteImagesCache(requireAppContext()) }

      settingsMdbListLink.onClick { openWebLink(Config.MDBLIST_URL) }
      settingsTmdbIcon.onClick { openWebLink(Config.TMDB_URL) }
      settingsJustWatchIcon.onClick { openWebLink(Config.JUST_WATCH_URL) }

      settingsVersion.onClick(safe = false) { onVersionClick() }
      settingsUserId.onClick(safe = false) { onVersionClick() }
    }
  }

  @SuppressLint("SetTextI18n")
  private fun render(uiState: SettingsMiscUiState) {
    uiState.run {
      with(binding) {
        userId.let { settingsUserId.text = it }
        settingsVersion.text = "v${BuildConfig.VER_NAME} (${BuildConfig.VER_CODE})"
      }
    }
  }

  private fun onVersionClick() {
    val clicksLeft = parentViewModel.onVersionClick()
    if (clicksLeft !in 1..3) return

    val message = resources.getQuantityString(R.plurals.textSettingsDeveloperClicksLeft, clicksLeft, clicksLeft)
    val snackbar = countdownSnackbar?.takeIf { it.isShownOrQueued }
    if (snackbar != null) {
      snackbar.setText(message).show()
    } else {
      countdownSnackbar = (requireActivity() as SnackbarHost)
        .provideSnackbarLayout()
        .showInfoSnackbar(message)
        .setAnchorView(binding.settingsVersion)
        .also { snackbars.add(it) }
    }
  }

  private fun openWebLink(url: String) {
    openWebUrl(url) ?: showSnack(MessageEvent.Info(R.string.errorCouldNotFindApp))
  }

  private fun contactDeveloper() {
    val email = getString(R.string.textSettingsContactEmail)
    try {
      startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
    } catch (_: ActivityNotFoundException) {
      showSnack(MessageEvent.Info(R.string.errorCouldNotFindApp))
    }
  }
}
