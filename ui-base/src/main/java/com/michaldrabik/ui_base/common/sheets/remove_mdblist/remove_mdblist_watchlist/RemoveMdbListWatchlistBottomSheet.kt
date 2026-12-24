package com.michaldrabik.ui_base.common.sheets.remove_mdblist.remove_mdblist_watchlist

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet
import com.michaldrabik.ui_base.databinding.ViewRemoveMdbListWatchlistBinding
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
class RemoveMdbListWatchlistBottomSheet :
  RemoveMdbListBottomSheet<RemoveMdbListWatchlistViewModel>(
    R.layout.view_remove_mdb_list_watchlist,
  ) {

  private val viewModel by viewModels<RemoveMdbListWatchlistViewModel>()
  private val binding by viewBinding(ViewRemoveMdbListWatchlistBinding::bind)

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
      viewRemoveMdbListWatchlistButtonNo.onClick {
        setFragmentResult(REQUEST_REMOVE_MDBLIST, bundleOf(RESULT to false))
        closeSheet()
      }
      viewRemoveMdbListWatchlistButtonYes.onClick {
        viewModel.removeFromMdbList(itemIds, itemType)
      }
    }
  }

  private fun render(uiState: RemoveMdbListWatchlistUiState) {
    uiState.run {
      isLoading?.let {
        with(binding) {
          viewRemoveMdbListWatchlistProgress.visibleIf(it)
          viewRemoveMdbListWatchlistButtonNo.visibleIf(!it, gone = false)
          viewRemoveMdbListWatchlistButtonNo.isClickable = !it
          viewRemoveMdbListWatchlistButtonYes.visibleIf(!it, gone = false)
          viewRemoveMdbListWatchlistButtonYes.isClickable = !it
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
      is MessageEvent.Info -> binding.viewRemoveMdbListWatchlistSnackHost.showInfoSnackbar(
        getString(message.textRestId),
      )
      is MessageEvent.Error -> binding.viewRemoveMdbListWatchlistSnackHost.showErrorSnackbar(
        getString(message.textRestId),
      )
    }
  }
}
