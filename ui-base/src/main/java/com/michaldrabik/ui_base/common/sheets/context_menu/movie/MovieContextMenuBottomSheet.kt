package com.michaldrabik.ui_base.common.sheets.context_menu.movie

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import com.michaldrabik.common.Config.SPOILERS_RATINGS_HIDE_SYMBOL
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_base.common.sheets.context_menu.ContextMenuBottomSheet
import com.michaldrabik.ui_base.common.sheets.context_menu.events.FinishUiEvent
import com.michaldrabik.ui_base.common.sheets.context_menu.events.RemoveMdbListUiEvent
import com.michaldrabik.ui_base.common.sheets.context_menu.events.SelectDateUiEvent
import com.michaldrabik.ui_base.common.sheets.context_menu.movie.helpers.MovieContextItem
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet.Result
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet.Mode
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.capitalizeWords
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.requireParcelable
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.ratingText
import com.michaldrabik.ui_navigation.java.NavigationArgs
import dagger.hilt.android.AndroidEntryPoint
import java.time.ZoneOffset.UTC
import java.util.Locale

@AndroidEntryPoint
class MovieContextMenuBottomSheet : ContextMenuBottomSheet() {

  private val viewModel by viewModels<MovieContextMenuViewModel>()
  private val revealedSpoilers by viewModels<RevealedSpoilers>()

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()

    launchAndRepeatStarted(
      { viewModel.messageFlow.collect { renderSnackbar(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
      { viewModel.uiState.collect { render(it) } },
      doAfterLaunch = { viewModel.loadMovie(itemId) },
    )
  }

  override fun setupView() {
    super.setupView()
    with(binding) {
      contextMenuItemPlaceholder.setImageResource(R.drawable.ic_film)
      contextMenuItemMoveToMyButton.text = getString(R.string.textMoveToMyMovies)
      contextMenuItemRemoveFromMyButton.text = getString(R.string.textRemoveFromMyMovies)

      contextMenuItemMoveToMyButton.onClick { viewModel.moveToMyMovies() }
      contextMenuItemRemoveFromMyButton.onClick { viewModel.removeFromMyMovies() }
      contextMenuItemMoveToWatchlistButton.onClick { viewModel.moveToWatchlist() }
      contextMenuItemRemoveFromWatchlistButton.onClick { viewModel.removeFromWatchlist() }
      contextMenuItemMoveToHiddenButton.onClick { viewModel.moveToHidden() }
      contextMenuItemRemoveFromHiddenButton.onClick { viewModel.removeFromHidden() }
      contextMenuItemPinButton.onClick { viewModel.addToTopPinned() }
      contextMenuItemUnpinButton.onClick { viewModel.removeFromTopPinned() }
    }
  }

  private fun render(uiState: MovieContextMenuUiState) {
    uiState.run {
      isLoading?.let { isLoading ->
        when {
          isLoading -> binding.contextMenuItemProgress.show()
          else -> binding.contextMenuItemProgress.hide()
        }
        binding.contextMenuItemButtonsLayout.visibleIf(!isLoading, gone = false)
      }
      item?.let {
        renderItem(it)
        renderImage(it.image)
      }
    }
  }

  private fun renderItem(item: MovieContextItem) {
    with(binding) {
      contextMenuItemTitle.text =
        if (item.translation?.title.isNullOrBlank()) {
          item.movie.title
        } else {
          item.translation?.title
        }

      renderItemDescription(item)
      renderItemRating(item)

      contextMenuItemNetwork.text = when {
        item.movie.released != null -> item.dateFormat?.format(item.movie.released)?.capitalizeWords()
        else -> String.format(Locale.ENGLISH, "%d", item.movie.year)
      }

      contextMenuRatingStar.visibleIf(item.movie.rating > 0)

      contextMenuUserRating.text = item.userRating.ratingText()
      contextMenuUserRating.visibleIf(item.userRating != null)
      contextMenuUserRatingStar.visibleIf(item.userRating != null)

      contextMenuItemDescription.visibleIf(item.movie.overview.isNotBlank())
      contextMenuItemNetwork.visibleIf(item.movie.released != null || item.movie.year > 0)

      contextMenuItemPinButton.visibleIf(!item.isPinnedTop)
      contextMenuItemUnpinButton.visibleIf(item.isPinnedTop)

      contextMenuItemMoveToMyButton.visibleIf(!item.isMyMovie)
      contextMenuItemMoveToWatchlistButton.visibleIf(!item.isWatchlist)
      contextMenuItemMoveToHiddenButton.visibleIf(!item.isHidden)

      contextMenuItemRemoveFromMyButton.visibleIf(item.isMyMovie)
      contextMenuItemRemoveFromWatchlistButton.visibleIf(item.isWatchlist)
      contextMenuItemRemoveFromHiddenButton.visibleIf(item.isHidden)

      contextMenuItemBadge.visibleIf(item.isMyMovie || item.isWatchlist)
      val color = if (item.isMyMovie) colorAccent else colorGray
      ImageViewCompat.setImageTintList(contextMenuItemBadge, ColorStateList.valueOf(color))

      if (!item.isInCollection()) {
        contextMenuItemMoveToMyButton.text = getString(R.string.textAddToMyMovies)
        contextMenuItemMoveToWatchlistButton.text = getString(R.string.textAddToWatchlist)
        contextMenuItemMoveToHiddenButton.text = getString(R.string.textHide)
      }
    }
  }

  private fun renderItemDescription(item: MovieContextItem) {
    with(binding) {
      val description =
        if (item.translation?.overview.isNullOrBlank()) {
          item.movie.overview
        } else {
          item.translation?.overview
        }

      val isMyMovieHidden = item.spoilers.isMyMoviesHidden && item.isMyMovie
      val isWatchlistHidden = item.spoilers.isWatchlistMoviesHidden && item.isWatchlist
      val isHiddenMovieHidden = item.spoilers.isHiddenMoviesHidden && item.isHidden
      val isNotCollectedHidden = item.spoilers.isNotCollectedMoviesHidden && (!item.isInCollection())

      revealedSpoilers.bind(
        view = contextMenuItemDescription,
        itemId = itemId,
        text = description.orEmpty(),
        isHidden = isMyMovieHidden || isWatchlistHidden || isHiddenMovieHidden || isNotCollectedHidden,
        isTapToReveal = item.spoilers.isTapToReveal,
        onRevealed = { contextMenuItemDescription.enableFoldOnClick() },
      )
    }
  }

  private fun renderItemRating(item: MovieContextItem) {
    with(binding) {
      val rating = String.format(Locale.ENGLISH, "%.1f", item.movie.rating)

      val isMyHidden = item.spoilers.isMyMoviesRatingsHidden && item.isMyMovie
      val isWatchlistHidden = item.spoilers.isWatchlistMoviesRatingsHidden && item.isWatchlist
      val isHiddenShowHidden = item.spoilers.isHiddenMoviesRatingsHidden && item.isHidden
      val isNotCollectedHidden = item.spoilers.isNotCollectedMoviesRatingsHidden && (!item.isInCollection())

      contextMenuRating.visibleIf(item.movie.rating > 0)
      contextMenuRatingStar.visibleIf(item.movie.rating > 0)
      revealedSpoilers.bind(
        view = contextMenuRating,
        itemId = itemId,
        text = rating,
        isHidden = isMyHidden || isWatchlistHidden || isHiddenShowHidden || isNotCollectedHidden,
        isTapToReveal = item.spoilers.isTapToReveal,
        hiddenText = SPOILERS_RATINGS_HIDE_SYMBOL,
      )
    }
  }

  private fun handleEvent(event: Event<*>) {
    when (val result = event.peek()) {
      is RemoveMdbListUiEvent -> when {
        result.removeProgress -> openRemoveMdbListSheet(
          R.id.actionMovieItemContextDialogToRemoveMdbListProgress,
          Mode.MOVIE,
        )
        result.removeWatchlist -> openRemoveMdbListSheet(
          R.id.actionMovieItemContextDialogToRemoveMdbListWatchlist,
          Mode.MOVIE,
        )
        else -> close()
      }
      is SelectDateUiEvent -> openDateSelection(result.movie)
      is FinishUiEvent -> if (result.isSuccess) close()
      else -> throw IllegalStateException()
    }
  }

  private fun openDateSelection(movie: Movie) {
    setFragmentResultListener(DateSelectionBottomSheet.REQUEST_DATE_SELECTION) { _, bundle ->
      when (val result = bundle.requireParcelable<Result>(DateSelectionBottomSheet.RESULT_DATE_SELECTION)) {
        is Result.Now -> viewModel.moveToMyMovies(isCustomDateSelected = true)
        is Result.CustomDate -> viewModel.moveToMyMovies(isCustomDateSelected = true, customDate = result.date)
        is Result.ReleaseDate -> viewModel.moveToMyMovies(isCustomDateSelected = true, customDate = result.date)
      }
    }
    val options = DateSelectionBottomSheet.createBundle(movie.released?.atStartOfDay(UTC))
    navigateTo(R.id.actionMovieItemContextDialogToDateSelection, options)
  }

  override fun openDetails() {
    val bundle = bundleOf(NavigationArgs.ARG_MOVIE_ID to itemId.id)
    navigateTo(R.id.actionMovieItemContextDialogToMovieDetails, bundle)
  }
}
