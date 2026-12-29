package com.michaldrabik.ui_base.common.sheets.ratings

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.michaldrabik.ui_base.BaseBottomSheetFragment
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewRateListSheetBinding
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.showErrorSnackbar
import com.michaldrabik.ui_base.utilities.extensions.showInfoSnackbar
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_navigation.java.NavigationArgs
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RatingsListBottomSheet : BaseBottomSheetFragment(R.layout.view_rate_list_sheet) {

  companion object {
    const val REQUEST_OPEN_TITLE = "ratings.open_title"
    private const val MAX_ITEMS = 100

    fun create(items: List<RatingsListItem>) =
      RatingsListBottomSheet().apply {
        arguments = Bundle().apply {
          putParcelableArrayList(NavigationArgs.ARG_OPTIONS, ArrayList(items.take(MAX_ITEMS)))
        }
      }
  }

  private val viewModel by viewModels<RatingsListViewModel>()
  private val binding by viewBinding(ViewRateListSheetBinding::bind)

  override fun getTheme(): Int = R.style.CustomBottomSheetDialog

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    val adapter = RatingsListAdapter(viewModel::edit) { prompt ->
      val result = Bundle().apply {
        putParcelable(NavigationArgs.ARG_OPTIONS, prompt)
        putParcelableArrayList(NavigationArgs.ARG_LIST, ArrayList(viewModel.uiState.value.items))
      }
      setFragmentResult(REQUEST_OPEN_TITLE, result)
      dismiss()
    }
    with(binding) {
      viewRateListRecycler.layoutManager = LinearLayoutManager(requireContext())
      viewRateListRecycler.itemAnimator = null
      viewRateListRecycler.adapter = adapter
      viewRateListButton.onClick { viewModel.saveRatings() }
    }

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it, adapter) } },
      { viewModel.messageFlow.collect { renderSnackbar(it) } },
      { viewModel.eventFlow.collect { if (it is RatingsSavedUiEvent) closeWithSuccess(it.count) } },
    )
  }

  private fun render(
    uiState: RatingsListUiState,
    adapter: RatingsListAdapter,
  ) {
    isCancelable = !uiState.isLoading
    adapter.render(uiState)
    val count = uiState.count
    with(binding) {
      viewRateListProgress.visibleIf(uiState.isLoading)
      viewRateListButton.visibleIf(!uiState.isLoading, gone = false)
      viewRateListButton.isEnabled = count > 0 && !uiState.requiresRating
      viewRateListButton.text = when {
        uiState.requiresRating -> getString(R.string.textRateBeforePosting)
        uiState.hasComments -> getString(R.string.textRateAndPostCount, count)
        count > 0 -> getString(R.string.textRateCount, count)
        else -> getString(R.string.textRate)
      }
    }
  }

  private fun renderSnackbar(message: MessageEvent) {
    when (message) {
      is MessageEvent.Info -> binding.viewRateListSnackHost.showInfoSnackbar(getString(message.textRestId))
      is MessageEvent.Error -> binding.viewRateListSnackHost.showErrorSnackbar(getString(message.textRestId))
    }
  }

  private fun closeWithSuccess(count: Int) {
    setFragmentResult(NavigationArgs.REQUEST_RATING, bundleOf(NavigationArgs.ARG_COUNT to count))
    dismiss()
  }
}
