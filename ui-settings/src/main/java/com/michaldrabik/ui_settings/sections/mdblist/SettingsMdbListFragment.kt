package com.michaldrabik.ui_settings.sections.mdblist

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.mdblist.MdbListStatus
import com.michaldrabik.ui_base.mdblist.UploadReview
import com.michaldrabik.ui_base.mdblist.showUploadReview
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openMdbListSignIn
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.databinding.FragmentSettingsMdbListBinding
import com.michaldrabik.ui_model.MdbListSyncSchedule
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
    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.messageFlow.collect { showSnack(it) } },
      doAfterLaunch = { viewModel.loadSettings() },
    )
  }

  private fun render(uiState: SettingsMdbListUiState) {
    renderUpload(uiState.status, uiState.review)
    uiState.run {
      with(binding) {
        settingsMdbListAuthorizeProgress.visibleIf(isSigningOut)
        settingsMdbListImport.visibleIf(isSignedInMdbList)
        settingsMdbListQuickSync.visibleIf(isSignedInMdbList)
        settingsMdbListQuickRemove.visibleIf(isSignedInMdbList)
        settingsMdbListUpload.visibleIf(isSignedInMdbList)
        settingsMdbListIcon.visibleIf(!isSignedInMdbList && !isSigningOut)
        settingsMdbListAuthorizeIcon.visibleIf(isSignedInMdbList)

        settingsMdbListImportSwitch.isChecked = settings?.mdbListSyncSchedule == MdbListSyncSchedule.AUTOMATIC
        settingsMdbListImport.onClick {
          viewModel.enableAutomaticImport(!settingsMdbListImportSwitch.isChecked)
        }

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

  private fun renderUpload(
    status: MdbListStatus?,
    review: UploadReview?,
  ) {
    val isUploading = status?.sync?.isUpload == true
    val text = when {
      status == null -> ""
      isUploading -> getString(R.string.textMdbListUploading)
      !status.isOnline -> getString(R.string.textMdbListOffline)
      status.sync != null -> getString(R.string.textSettingsMdbListUploadSyncing)
      status.lastSync == null -> getString(R.string.textSettingsMdbListUploadFirstSync)
      status.limitedUntil != null -> getString(R.string.textMdbListLimit, status.limitedUntil)
      status.hasPendingUploads -> getString(R.string.textSettingsMdbListUploadPending)
      review == null -> getString(R.string.textSettingsMdbListUploadNothing)
      status.isUploadChanged -> getString(R.string.textSettingsMdbListUploadChanged)
      else -> getString(R.string.textSettingsMdbListUploadSummary)
    }
    with(binding) {
      if (settingsMdbListUploadDescription.text.toString() != text) settingsMdbListUploadDescription.text = text
      settingsMdbListUploadTitle.alpha = if (review != null || isUploading) 1F else 0.45F
      settingsMdbListUploadProgress.visibleIf(isUploading, gone = false)
      settingsMdbListUpload.onClick { review?.let { requireContext().showUploadReview(it) } }
      settingsMdbListUpload.isEnabled = review != null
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
