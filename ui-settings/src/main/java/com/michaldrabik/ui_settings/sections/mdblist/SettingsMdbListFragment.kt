package com.michaldrabik.ui_settings.sections.mdblist

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.work.WorkInfo.State
import androidx.work.WorkManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.mdblist.MdbListSyncWorker
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openMdbListSignIn
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.databinding.FragmentSettingsMdbListBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SettingsMdbListFragment : BaseFragment<SettingsMdbListViewModel>(R.layout.fragment_settings_mdb_list) {

  override val viewModel by viewModels<SettingsMdbListViewModel>()
  private val binding by viewBinding(FragmentSettingsMdbListBinding::bind)

  @Inject lateinit var session: MdbListSession

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
    setupWorkManager()
    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.messageFlow.collect { showSnack(it) } },
      doAfterLaunch = { viewModel.loadSettings() },
    )
  }

  private fun setupView() {
    with(binding) {
      settingsMdbListSync.onClick {
        navigateTo(R.id.actionSettingsFragmentToMdbListSync)
      }
    }
  }

  private fun setupWorkManager() {
    WorkManager
      .getInstance(requireAppContext())
      .getWorkInfosByTagLiveData(MdbListSyncWorker.TAG_ID)
      .observe(viewLifecycleOwner) {
        binding.settingsMdbListSyncProgress.visibleIf(it.any { work -> work.state == State.RUNNING })
      }
  }

  private fun render(uiState: SettingsMdbListUiState) {
    uiState.run {
      with(binding) {
        settingsMdbListAuthorizeProgress.visibleIf(isSigningOut)
        settingsMdbListSync.visibleIf(isSignedInMdbList)
        settingsMdbListQuickSync.visibleIf(isSignedInMdbList)
        settingsMdbListQuickRemove.visibleIf(isSignedInMdbList)
        settingsMdbListIcon.visibleIf(!isSignedInMdbList && !isSigningOut)
        settingsMdbListAuthorizeIcon.visibleIf(isSignedInMdbList)

        settingsMdbListQuickRemoveSwitch.isChecked = settings?.mdbListQuickRemoveEnabled ?: false
        settingsMdbListQuickRemove.onClick {
          viewModel.enableQuickRemove(!settingsMdbListQuickRemoveSwitch.isChecked)
        }

        settingsMdbListQuickSyncSwitch.isChecked = settings?.mdbListQuickSyncEnabled ?: false
        settingsMdbListQuickSync.onClick {
          val isChecked = settingsMdbListQuickSyncSwitch.isChecked
          viewModel.enableQuickSync(!isChecked)
        }

        settingsMdbListAuthorize.isEnabled = !isSigningOut && (isSignedInMdbList || session.isConfigured)
        settingsMdbListAuthorize.onClick {
          if (isSignedInMdbList) {
            showLogoutDialog()
          } else if (!isSigningOut) {
            openMdbListSignIn(session, ::showSnack)
          }
        }

        settingsMdbListAuthorizeSummary.text = when {
          isSignedInMdbList -> when {
            mdbListUsername.isNotEmpty() -> getString(
              R.string.textSettingsMdbListAuthorizeSummarySignOutUser,
              mdbListUsername,
            )
            else -> getString(R.string.textSettingsMdbListAuthorizeSummarySignOut)
          }
          else -> getString(R.string.textSettingsMdbListAuthorizeSummarySignIn)
        }
      }
    }
  }

  private fun showLogoutDialog() {
    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setTitle(R.string.textSettingsLogoutTitle)
      .setMessage(R.string.textSettingsLogoutMessage)
      .setPositiveButton(R.string.textYes) { _, _ ->
        viewModel.logoutMdbList()
      }.setNegativeButton(R.string.textCancel) { _, _ -> }
      .show()
  }
}
