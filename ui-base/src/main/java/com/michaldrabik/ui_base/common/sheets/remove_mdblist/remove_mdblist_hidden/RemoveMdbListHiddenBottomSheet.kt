package com.michaldrabik.ui_base.common.sheets.remove_mdblist.remove_mdblist_hidden

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet
import com.michaldrabik.ui_base.databinding.ViewRemoveMdbListHiddenBinding
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.showErrorSnackbar
import com.michaldrabik.ui_base.utilities.extensions.showInfoSnackbar
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_navigation.java.NavigationArgs.REQUEST_REMOVE_MDBLIST
import com.michaldrabik.ui_navigation.java.NavigationArgs.RESULT
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RemoveMdbListHiddenBottomSheet :
  RemoveMdbListBottomSheet<RemoveMdbListHiddenViewModel>(
    R.layout.view_remove_mdb_list_hidden,
  ) {

  private val viewModel by viewModels<RemoveMdbListHiddenViewModel>()
  private val binding by viewBinding(ViewRemoveMdbListHiddenBinding::bind)

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()

    launchAndRepeatStarted(
      { viewModel.messageFlow.collect { renderSnackbar(it) } },
      { viewModel.uiState.collect { render(it) } },
    )
  }

  private fun setupView() {
    with(binding) {
      viewRemoveMdbListHiddenButtonNo.onClick {
        setFragmentResult(REQUEST_REMOVE_MDBLIST, bundleOf(RESULT to false))
        closeSheet()
      }
      viewRemoveMdbListHiddenButtonYes.onClick {
        viewModel.removeFromMdbList(itemIds, itemType)
      }
    }
  }

  @SuppressLint("SetTextI18n")
  private fun render(uiState: RemoveMdbListHiddenUiState) {
    uiState.run {
      isLoading?.let {
        with(binding) {
          viewRemoveMdbListHiddenProgress.visibleIf(it)
          viewRemoveMdbListHiddenButtonNo.visibleIf(!it, gone = false)
          viewRemoveMdbListHiddenButtonNo.isClickable = !it
          viewRemoveMdbListHiddenButtonYes.visibleIf(!it, gone = false)
          viewRemoveMdbListHiddenButtonYes.isClickable = !it
        }
      }
      isFinished?.let {
        if (it) {
          setFragmentResult(REQUEST_REMOVE_MDBLIST, bundleOf(RESULT to true))
          closeSheet()
        }
      }
    }
  }

  private fun renderSnackbar(message: MessageEvent) {
    when (message) {
      is MessageEvent.Info -> binding.viewRemoveMdbListHiddenSnackHost.showInfoSnackbar(getString(message.textRestId))
      is MessageEvent.Error -> binding.viewRemoveMdbListHiddenSnackHost.showErrorSnackbar(getString(message.textRestId))
    }
  }
}
