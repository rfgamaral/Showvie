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
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.UserRating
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

    fun create(prompt: RatingPrompt): RatingsBottomSheet {
      val options = with(prompt) {
        Options(id, Options.Type.valueOf(type.name), seasonNumber, episodeNumber, showId, prompt)
      }
      return RatingsBottomSheet().apply { arguments = bundleOf(NavigationArgs.ARG_OPTIONS to options) }
    }

    private const val INITIAL_RATING = 5F
  }

  private val viewModel by viewModels<RatingsSheetViewModel>()
  private val binding by viewBinding(ViewRateSheetBinding::bind)

  private val options by lazy { requireParcelable<Options>(NavigationArgs.ARG_OPTIONS) }
  private val id by lazy { options.id }
  private val type by lazy { options.type }

  private val starsViews by lazy {
    with(binding) { listOf(star1, star2, star3, star4, star5, star6, star7, star8, star9, star10) }
  }
  private var selectedRating = INITIAL_RATING

  override fun getTheme(): Int = R.style.CustomBottomSheetDialog

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.messageFlow.collect { renderSnackbar(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
      doAfterLaunch = { viewModel.loadRating(id, type) },
    )
  }

  private fun setupView() {
    options.prompt?.let {
      with(binding.viewRateSheetPrompt) {
        root.visible()
        ratingPromptPoster.loadPoster(it)
        ratingPromptTitle.text = it.title
        ratingPromptSubtitle.text = it.subtitle(requireContext())
      }
    }
    renderRating(INITIAL_RATING)
    starsViews.forEachIndexed { index, star ->
      star.setOnClickListener {
        val value = index + 1F
        renderRating(if (selectedRating == value && value > 1) value - 0.5F else value, animate = true)
      }
    }
    binding.viewRateSheetSaveButton.onClick { viewModel.saveRating(options, selectedRating) }
    binding.viewRateSheetRemoveButton.onClick { viewModel.saveRating(options, null) }
  }

  private fun render(uiState: RatingsUiState) {
    with(uiState) {
      with(binding) {
        isLoading?.let {
          viewRateSheetProgress.visibleIf(it)
          viewRateSheetSaveButton.visibleIf(!it, gone = false)
          viewRateSheetRemoveButton.visibleIf(!it, gone = false)
          starsViews.forEach { view -> view.isEnabled = !it }
        }
        rating?.let {
          viewRateSheetSaveButton.isEnabled = true
          if (isLoading != true) {
            viewRateSheetRemoveButton.visibleIf(it != UserRating.EMPTY)
          }
          viewRateSheetStarsLayout.visible()
          if (it != UserRating.EMPTY && isLoading != true) {
            renderRating(it.rating)
          }
        }
      }
    }
  }

  private fun renderRating(
    rate: Float,
    animate: Boolean = false,
  ) {
    val currentRating = selectedRating
    selectedRating = rate.coerceIn(1F..10F)
    starsViews.forEachIndexed { index, view -> view.setStar(index, selectedRating) }
    if (animate && currentRating != selectedRating) {
      val direction = if (currentRating > selectedRating) Direction.RIGHT else Direction.LEFT
      binding.viewRateSheetRating.setValueAnimated(selectedRating.ratingText(), direction)
    } else {
      binding.viewRateSheetRating.setValue(selectedRating.ratingText())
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
    val prompt: RatingPrompt? = null,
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
