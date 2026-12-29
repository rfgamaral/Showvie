package com.michaldrabik.ui_base.common.sheets.ratings

import android.os.Bundle
import android.os.Parcelable
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import com.michaldrabik.ui_base.BaseBottomSheetFragment
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.views.RateValueView.Direction
import com.michaldrabik.ui_base.databinding.ViewRateSheetBinding
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.requireParcelable
import com.michaldrabik.ui_base.utilities.extensions.showErrorSnackbar
import com.michaldrabik.ui_base.utilities.extensions.showInfoSnackbar
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.ratingText
import com.michaldrabik.ui_navigation.java.NavigationArgs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.parcelize.Parcelize

@AndroidEntryPoint
class RatingsBottomSheet : BaseBottomSheetFragment(R.layout.view_rate_sheet) {

  companion object {
    fun createBundle(
      id: IdTmdb,
      type: Options.Type,
      seasonNumber: Int? = null,
      episodeNumber: Int? = null,
      showId: IdTmdb? = null,
    ): Bundle {
      val options = Options(id, type, seasonNumber, episodeNumber, showId)
      return bundleOf(NavigationArgs.ARG_OPTIONS to options)
    }

    fun create(item: RatingsListItem): RatingsBottomSheet {
      val options = with(item.prompt) {
        Options(id, Options.Type.valueOf(type.name), seasonNumber, episodeNumber, showId, item)
      }
      return RatingsBottomSheet().apply { arguments = bundleOf(NavigationArgs.ARG_OPTIONS to options) }
    }
  }

  private val viewModel by viewModels<RatingsSheetViewModel>()
  private val binding by viewBinding(ViewRateSheetBinding::bind)

  private val options by lazy { requireParcelable<Options>(NavigationArgs.ARG_OPTIONS) }

  override fun getTheme(): Int = R.style.CustomBottomSheetDialog

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    val editor = RatingCommentEditor(binding.viewRateSheetComment, inline = true)
    setupView()

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it, editor) } },
      { viewModel.messageFlow.collect { renderSnackbar(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
    )
  }

  private fun setupView() {
    options.draft?.prompt?.let {
      with(binding.viewRateSheetPrompt) {
        root.visible()
        ratingPromptPoster.loadPoster(it)
        ratingPromptTitle.text = it.title
        ratingPromptSubtitle.text = it.subtitle(requireContext())
        ratingPromptSubtitle.visibleIf(ratingPromptSubtitle.text.isNotEmpty())
      }
    }
    with(binding) {
      viewRateSheetStarsLayout.onRatingSelected = { value ->
        viewModel.edit { it.copy(rating = value) }
      }
      viewRateSheetSaveButton.onClick { viewModel.saveRating() }
      viewRateSheetRemoveButton.onClick { viewModel.saveRating(remove = true) }
    }
  }

  private fun render(
    state: RatingsUiState,
    editor: RatingCommentEditor,
  ) {
    isCancelable = !state.isLoading
    val item = state.item ?: return
    with(binding) {
      viewRateSheetProgress.visibleIf(state.isLoading)
      viewRateSheetSaveButton.visibleIf(!state.isLoading, gone = false)
      viewRateSheetSaveButton.isEnabled = item.rating > 0
      viewRateSheetSaveButton.setText(if (item.hasComment) R.string.textRateAndPost else R.string.textRate)
      viewRateSheetRemoveButton.visibleIf(state.canRemove && !state.isLoading)
      viewRateSheetStarsLayout.isEnabled = !state.isLoading
      val previous = viewRateSheetStarsLayout.selectedRating
      viewRateSheetStarsLayout.setRating(item.rating)
      if (previous != item.rating && previous > 0) {
        val direction = if (previous > item.rating) Direction.RIGHT else Direction.LEFT
        viewRateSheetRating.setValueAnimated(item.rating.ratingText(), direction)
      } else {
        viewRateSheetRating.setValue(item.rating.ratingText())
      }
      editor.bind(item, state.canComment, !state.isLoading) { comment, spoiler ->
        viewModel.edit { it.copy(comment = comment, spoiler = spoiler) }
      }
    }
  }

  private fun renderSnackbar(message: MessageEvent) {
    when (message) {
      is MessageEvent.Info -> binding.viewRateSheetSnackHost.showInfoSnackbar(getString(message.textRestId))
      is MessageEvent.Error -> binding.viewRateSheetSnackHost.showErrorSnackbar(getString(message.textRestId))
    }
  }

  private fun handleEvent(event: Event<*>) {
    when (event) {
      is FinishUiEvent -> closeWithSuccess(event.operation)
    }
  }

  private fun closeWithSuccess(operation: Options.Operation) {
    val result = bundleOf(NavigationArgs.RESULT to operation)
    setFragmentResult(NavigationArgs.REQUEST_RATING, result)
    dismiss()
  }

  @Parcelize
  data class Options(
    val id: IdTmdb,
    val type: Type,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val showId: IdTmdb?,
    val draft: RatingsListItem? = null,
  ) : Parcelable {

    enum class Type {
      SHOW,
      MOVIE,
      EPISODE,
      SEASON,
    }

    @Parcelize
    enum class Operation : Parcelable {
      SAVE,
      REMOVE,
    }
  }
}
