package com.michaldrabik.ui_mdblist_sync

import android.os.Bundle
import android.view.View
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import com.michaldrabik.common.extensions.dateFromMillis
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.mdblist.showUploadReview
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.capitalizeWords
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openMdbListSignIn
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_mdblist_sync.MdbListSyncUiEvent.Finish
import com.michaldrabik.ui_mdblist_sync.databinding.FragmentMdbListSyncBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MdbListSyncFragment : BaseFragment<MdbListSyncViewModel>(R.layout.fragment_mdb_list_sync) {

  override val viewModel by viewModels<MdbListSyncViewModel>()
  private val binding by viewBinding(FragmentMdbListSyncBinding::bind)

  @Inject lateinit var session: MdbListSession

  override fun onResume() {
    super.onResume()
    hideNavigation()
  }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    binding.mdbListSyncToolbar.setOnClickListener { activity?.onBackPressed() }
    setupInsets()

    activity?.window?.addFlags(FLAG_KEEP_SCREEN_ON)

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
      { viewModel.messageFlow.collect { showSnack(it) } },
      doAfterLaunch = { viewModel.invalidate() },
    )
  }

  override fun onDestroyView() {
    activity?.window?.clearFlags(FLAG_KEEP_SCREEN_ON)
    super.onDestroyView()
  }

  private fun setupInsets() {
    binding.mdbListSyncRoot.doOnApplyWindowInsets { view, insets, _, _ ->
      val inset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
      view.updatePadding(top = inset)
    }
  }

  private fun render(uiState: MdbListSyncUiState) {
    uiState.run {
      with(binding) {
        isProgress.let {
          mdbListSyncButton.visibleIf(!it, false)
          mdbListSyncProgress.visibleIf(it)
          mdbListSyncUpload.visibleIf(isAuthorized && review != null && !it)
          mdbListLastSyncTimestamp.visibleIf(isAuthorized && !it && lastMdbListSyncTimestamp > 0)
        }
        mdbListSyncStatus.text = progressStatus
        mdbListSyncDescription.setText(
          when {
            !isAuthorized -> R.string.textMdbListSyncDescription
            isProgress -> R.string.textMdbListSyncRunning
            !isOnline -> R.string.textMdbListOffline
            error != null -> error
            pending -> R.string.textMdbListPending
            review != null -> R.string.textMdbListLocal
            lastMdbListSyncTimestamp == 0L -> R.string.textMdbListWaiting
            else -> R.string.textMdbListCurrent
          },
        )

        if (lastMdbListSyncTimestamp != 0L) {
          val date = dateFormat?.format(dateFromMillis(lastMdbListSyncTimestamp).toLocalZone())?.capitalizeWords()
          mdbListLastSyncTimestamp.text = getString(R.string.textMdbListSyncLastTimestamp, date)
        }

        if (isAuthorized) {
          mdbListSyncUpload.onClick { review?.let { requireContext().showUploadReview(it) } }
          mdbListSyncButton.isEnabled = true
          mdbListSyncButton.text = getString(R.string.textMdbListSyncStart)
          mdbListSyncButton.onClick { viewModel.startSync() }
        } else {
          mdbListSyncButton.isEnabled = session.isConfigured
          mdbListSyncButton.text = getString(R.string.textSettingsMdbListAuthorizeTitle)
          mdbListSyncButton.onClick {
            openMdbListSignIn(session, ::showSnack)
          }
        }
      }
    }
  }

  private fun handleEvent(event: Event<*>) {
    when (event) {
      Finish -> activity?.onBackPressed()
    }
  }
}
