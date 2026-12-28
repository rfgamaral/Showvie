package com.michaldrabik.ui_movie

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
import android.content.res.Configuration.ORIENTATION_PORTRAIT
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.annotation.IdRes
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.os.bundleOf
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateMargins
import androidx.core.view.updatePadding
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade
import com.google.android.material.snackbar.Snackbar
import com.michaldrabik.common.Config.IMAGE_FADE_DURATION_MS
import com.michaldrabik.common.Config.SPOILERS_HIDE_SYMBOL
import com.michaldrabik.common.Config.SPOILERS_REGEX
import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.dateFromMillis
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet.Result
import com.michaldrabik.ui_base.common.sheets.links.LinksBottomSheet
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options.Operation
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options.Type
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet
import com.michaldrabik.ui_base.utilities.SnackbarHost
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.capitalizeWords
import com.michaldrabik.ui_base.utilities.extensions.copyToClipboard
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.fadeIf
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.navigateToSafe
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.onLongClick
import com.michaldrabik.ui_base.utilities.extensions.openWebUrl
import com.michaldrabik.ui_base.utilities.extensions.requireLong
import com.michaldrabik.ui_base.utilities.extensions.requireParcelable
import com.michaldrabik.ui_base.utilities.extensions.screenHeight
import com.michaldrabik.ui_base.utilities.extensions.screenWidth
import com.michaldrabik.ui_base.utilities.extensions.showInfoSnackbar
import com.michaldrabik.ui_base.utilities.extensions.titleDetails
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.extensions.withFailListener
import com.michaldrabik.ui_base.utilities.extensions.withSuccessListener
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_comments.fragment.CommentsFragment
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageFamily.MOVIE
import com.michaldrabik.ui_model.ImageStatus.UNAVAILABLE
import com.michaldrabik.ui_model.ImageType.FANART
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.RatingState
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_model.Translation
import com.michaldrabik.ui_model.ratingText
import com.michaldrabik.ui_movie.MovieDetailsEvent.Finish
import com.michaldrabik.ui_movie.MovieDetailsEvent.OpenDateSelectionSheet
import com.michaldrabik.ui_movie.MovieDetailsEvent.RemoveFromMdbList
import com.michaldrabik.ui_movie.MovieDetailsEvent.RequestWidgetsUpdate
import com.michaldrabik.ui_movie.databinding.FragmentMovieDetailsBinding
import com.michaldrabik.ui_movie.helpers.MovieDetailsMeta
import com.michaldrabik.ui_movie.views.AddToMoviesButton.State.ADD
import com.michaldrabik.ui_movie.views.AddToMoviesButton.State.IN_HIDDEN
import com.michaldrabik.ui_movie.views.AddToMoviesButton.State.IN_MY_MOVIES
import com.michaldrabik.ui_movie.views.AddToMoviesButton.State.IN_WATCHLIST
import com.michaldrabik.ui_navigation.java.NavigationArgs
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_FAMILY
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_ID
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_MOVIE_ID
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_OPTIONS
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_TITLE
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_TYPE
import com.michaldrabik.ui_navigation.java.NavigationArgs.REQUEST_MANAGE_LISTS
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import java.time.ZoneOffset.UTC

@SuppressLint("SetTextI18n", "DefaultLocale", "SourceLockedOrientationActivity")
@AndroidEntryPoint
class MovieDetailsFragment : BaseFragment<MovieDetailsViewModel>(R.layout.fragment_movie_details) {

  override val navigationId = R.id.movieDetailsFragment
  val binding by viewBinding(FragmentMovieDetailsBinding::bind)

  override val viewModel by viewModels<MovieDetailsViewModel>()

  private val movieId by lazy { IdTmdb(requireLong(ARG_MOVIE_ID)) }

  private val imageHeight by lazy {
    if (resources.configuration.orientation == ORIENTATION_PORTRAIT) {
      screenHeight()
    } else {
      screenWidth()
    }
  }
  private val imageRatio by lazy { resources.getString(R.string.detailsImageRatio).toFloat() }
  private val imagePadded by lazy { resources.getBoolean(R.bool.detailsImagePadded) }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    requireActivity().requestedOrientation = SCREEN_ORIENTATION_PORTRAIT
    setupView()
    setupInsets()
    setFragmentResultListener(MovieHistoryBottomSheet.REQUEST_HISTORY) { _, result ->
      viewModel.onHistoryChanged(requireNotNull(result.getLongArray(ARG_OPTIONS)).toList())
    }

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.messageFlow.collect { renderSnack(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
      doAfterLaunch = {
        if (!isInitialized) {
          viewModel.loadDetails(movieId)
          isInitialized = true
        }
      },
    )
  }

  private fun setupView() {
    with(binding) {
      hideNavigation()
      movieDetailsImageGuideline.setGuidelineBegin((imageHeight * imageRatio).toInt())
      movieDetailsBackArrow.onClick { requireActivity().onBackPressed() }
      movieDetailsImage.onClick {
        val bundle = bundleOf(
          ARG_MOVIE_ID to movieId.id,
          ARG_FAMILY to MOVIE,
          ARG_TYPE to FANART,
        )
        navigateToSafe(R.id.actionMovieDetailsFragmentToArtGallery, bundle)
      }
      movieDetailsAddButton.run {
        isEnabled = false
        onAddMyMoviesClickListener = { viewModel.addToMyMovies() }
        onAddWatchLaterClickListener = { viewModel.addToWatchlist() }
        onRemoveClickListener = { viewModel.removeFromMyMovies() }
      }
      movieDetailsManageListsLabel.onClick { openListsDialog() }
      movieDetailsHideLabel.onClick { viewModel.addToHidden() }
      movieDetailsTitle.onClick {
        requireContext().copyToClipboard(movieDetailsTitle.text.toString())
        showSnack(MessageEvent.Info(R.string.textCopiedToClipboard))
      }
      movieDetailsDescription.onLongClick {
        requireContext().copyToClipboard(movieDetailsDescription.text.toString())
        showSnack(MessageEvent.Info(R.string.textCopiedToClipboard))
      }
    }
  }

  private fun setupInsets() {
    with(binding) {
      root.doOnApplyWindowInsets { view, insets, _, _ ->
        val inset = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        if (imagePadded) {
          movieDetailsMainLayout
            .updatePadding(top = inset.top)
        }
        movieDetailsMainContent.updatePadding(bottom = inset.bottom + dimenToPx(R.dimen.spaceNormal))
        (movieDetailsBackArrow.layoutParams as ViewGroup.MarginLayoutParams).updateMargins(top = inset.top)
      }
    }
  }

  private fun render(uiState: MovieDetailsUiState) {
    uiState.run {
      with(binding) {
        movie?.let { movie ->
          renderTitleDescription(movie, translation, followedState, spoilers)
          renderExtraInfo(movie, meta)
          movieDetailsStatus.text = getString(movie.status.displayName)
          movieDetailsActions.trailerChip.run {
            isEnabled = movie.trailer.isNotBlank()
            alpha = if (isEnabled) 1.0F else 0.35F
            onClick {
              openWebUrl(movie.trailer) ?: showSnack(MessageEvent.Info(R.string.errorCouldNotFindApp))
            }
          }
          movieDetailsActions.linksChip.run {
            onClick {
              val args = LinksBottomSheet.createBundle(movie)
              navigateToSafe(R.id.actionMovieDetailsFragmentToLinks, args)
            }
          }
          movieDetailsActions.commentsChip.visibleIf(meta?.isSignedIn == true)
          movieDetailsActions.commentsChip.onClick {
            val bundle = CommentsFragment.createBundle(movie)
            navigateToSafe(R.id.actionMovieDetailsFragmentToComments, bundle)
          }
          movieDetailsActions.shareChip.onClick { openShareSheet(movie) }
          movieDetailsAddButton.isEnabled = true
        }
        movieLoading?.let {
          movieDetailsMainLayout.fadeIf(!it, hardware = true)
          movieDetailsMainProgress.visibleIf(it)
        }
        followedState?.let {
          when {
            it.isMyMovie -> movieDetailsAddButton.setState(IN_MY_MOVIES, it.withAnimation)
            it.isWatchlist -> movieDetailsAddButton.setState(IN_WATCHLIST, it.withAnimation)
            it.isHidden -> movieDetailsAddButton.setState(IN_HIDDEN, it.withAnimation)
            else -> movieDetailsAddButton.setState(ADD, it.withAnimation)
          }
          movieDetailsHideLabel.visibleIf(!it.isHidden)
          renderWatchDates(it.watchDates, meta)
        }
        image?.let { renderImage(it) }
        listsCount?.let {
          val text =
            if (it > 0) {
              getString(R.string.textMovieManageListsCount, it)
            } else {
              getString(R.string.textMovieManageLists)
            }
          movieDetailsManageListsLabel.text = text
        }
        ratingState?.let { renderRating(it) }
      }
    }
  }

  private fun renderWatchDates(
    dates: List<Long>,
    meta: MovieDetailsMeta?,
  ) {
    with(binding.movieDetailsWatchedBadge) {
      visibleIf(dates.isNotEmpty())
      val first = dates.lastOrNull() ?: return
      text = meta?.watchedAtDateFormat?.format(dateFromMillis(first).toLocalZone())
      val showHistory = dates.size > 1 && meta?.isSignedIn == true
      val arrow = if (showHistory) R.drawable.ic_arrow_right else 0
      setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, arrow, 0)
      minimumHeight = if (showHistory) dimenToPx(R.dimen.spaceHuge) else 0
      if (showHistory) {
        contentDescription = "${getString(R.string.textMovieHistory, dates.size)}, $text"
        onClick {
          navigateToSafe(
            R.id.actionMovieDetailsFragmentToHistory,
            bundleOf(ARG_MOVIE_ID to movieId.id, ARG_TITLE to binding.movieDetailsTitle.text.toString()),
          )
        }
      } else {
        contentDescription = null
        setOnClickListener(null)
        isClickable = false
      }
    }
  }

  private fun renderTitleDescription(
    movie: Movie,
    translation: Translation?,
    followedState: MovieDetailsUiState.FollowedState?,
    spoilersSettings: SpoilersSettings?,
  ) {
    with(binding) {
      var title = movie.title
      var description = movie.overview

      if (translation?.title?.isNotBlank() == true) {
        title = translation.title
      }
      if (translation?.overview?.isNotBlank() == true) {
        description = translation.overview
      }

      if (followedState == null || spoilersSettings == null) {
        movieDetailsTitle.text = title
        movieDetailsDescription.text = description
        return
      }

      val isMyMovieHidden = spoilersSettings.isMyMoviesHidden && followedState.isMyMovie
      val isWatchlistHidden = spoilersSettings.isWatchlistMoviesHidden && followedState.isWatchlist
      val isHiddenMovieHidden = spoilersSettings.isHiddenMoviesHidden && followedState.isHidden
      val isNotCollectedHidden = spoilersSettings.isNotCollectedMoviesHidden && (!followedState.isInCollection())

      if (isMyMovieHidden || isWatchlistHidden || isHiddenMovieHidden || isNotCollectedHidden) {
        movieDetailsDescription.tag = description
        description = SPOILERS_REGEX.replace(description, SPOILERS_HIDE_SYMBOL)

        if (spoilersSettings.isTapToReveal) {
          with(movieDetailsDescription) {
            onClick {
              tag?.let { text = it.toString() }
              enableFoldOnClick()
            }
          }
        }
      }

      movieDetailsTitle.text = title
      movieDetailsDescription.text = description.ifBlank { getString(R.string.textNoDescription) }
    }
  }

  private fun renderExtraInfo(
    movie: Movie,
    meta: MovieDetailsMeta?,
  ) {
    val premiere = movie.released?.let { meta?.dateFormat?.format(it)?.capitalizeWords() }
      ?: movie.year
        .takeIf { it > 0 }
        ?.toString()
        .orEmpty()
    binding.movieDetailsExtraInfo.text = requireContext().titleDetails(
      premiere,
      movie.country,
      movie.runtime,
      movie.genres,
    )
  }

  private fun renderRating(rating: RatingState) {
    with(binding.movieDetailsActions.rateChip) {
      isEnabled = rating.rateLoading == false
      alpha = if (isEnabled) 1.0F else 0.35F

      text = if (rating.hasRating()) {
        "${rating.userRating?.rating.ratingText()} / 10"
      } else {
        getString(R.string.textMovieRate)
      }

      onClick {
        openRateDialog()
      }
    }
  }

  private fun renderImage(image: Image) {
    with(binding) {
      if (image.status == UNAVAILABLE) {
        movieDetailsImageProgress.gone()
        movieDetailsPlaceholder.visible()
        movieDetailsImage.isClickable = false
        movieDetailsImage.isEnabled = false
        return
      }
      Glide
        .with(this@MovieDetailsFragment)
        .load(image.fullFileUrl)
        .transform(CenterCrop())
        .transition(withCrossFade(IMAGE_FADE_DURATION_MS))
        .withFailListener {
          movieDetailsImageProgress.gone()
          movieDetailsPlaceholder.visible()
          movieDetailsImage.isClickable = true
          movieDetailsImage.isEnabled = true
        }.withSuccessListener {
          movieDetailsImageProgress.gone()
          movieDetailsPlaceholder.gone()
        }.into(movieDetailsImage)
    }
  }

  private fun renderSnack(event: MessageEvent) {
    if (event.textResId == R.string.errorMalformedMovie) {
      event.consume()?.let {
        val host = (requireActivity() as SnackbarHost).provideSnackbarLayout()
        val snack = host.showInfoSnackbar(getString(it), length = Snackbar.LENGTH_INDEFINITE) {
          viewModel.removeMalformedMovie(movieId)
        }
        snackbars.add(snack)
      }
      return
    }
    showSnack(event)
  }

  private fun handleEvent(event: Event<*>) {
    when (event) {
      is RemoveFromMdbList -> openRemoveMdbListSheet(event.navigationId)
      is OpenDateSelectionSheet -> openDateSelectionSheet(event.movie)
      is RequestWidgetsUpdate -> (requireAppContext() as WidgetsProvider).requestMoviesWidgetsUpdate()
      is Finish -> requireActivity().onBackPressed()
    }
  }

  private fun openRemoveMdbListSheet(
    @IdRes action: Int,
  ) {
    setFragmentResultListener(NavigationArgs.REQUEST_REMOVE_MDBLIST) { _, bundle ->
      if (bundle.getBoolean(NavigationArgs.RESULT, false)) {
        val text = resources.getString(R.string.textMdbListSyncComplete)
        (requireActivity() as SnackbarHost).provideSnackbarLayout().showInfoSnackbar(text)
      }
    }
    val args = RemoveMdbListBottomSheet.createBundle(movieId, RemoveMdbListBottomSheet.Mode.MOVIE)
    navigateToSafe(action, args)
  }

  private fun openDateSelectionSheet(movie: Movie) {
    setFragmentResultListener(DateSelectionBottomSheet.REQUEST_DATE_SELECTION) { _, bundle ->
      when (val result = bundle.requireParcelable<Result>(DateSelectionBottomSheet.RESULT_DATE_SELECTION)) {
        is Result.Now -> viewModel.addToMyMovies(isCustomDateSelected = true)
        is Result.CustomDate -> viewModel.addToMyMovies(isCustomDateSelected = true, customDate = result.date)
        is Result.ReleaseDate -> viewModel.addToMyMovies(isCustomDateSelected = true, customDate = result.date)
      }
    }
    val options = DateSelectionBottomSheet.createBundle(movie.released?.atStartOfDay(UTC))
    navigateToSafe(R.id.actionMovieDetailsFragmentToDateSelection, options)
  }

  private fun openShareSheet(movie: Movie) {
    val intent = Intent().apply {
      val text = buildList {
        add(movie.title)
        add("https://www.themoviedb.org/movie/${movie.tmdbId}")
        if (movie.ids.imdb.id
            .isNotBlank()
        ) {
          add("https://www.imdb.com/title/${movie.ids.imdb.id}")
          add("https://mdblist.com/movie/${movie.ids.imdb.id}")
        }
      }.joinToString("\n")
      action = Intent.ACTION_SEND
      putExtra(Intent.EXTRA_TEXT, text)
      type = "text/plain"
    }

    val shareIntent = Intent.createChooser(intent, getString(R.string.textShareTitle, movie.title))
    startActivity(shareIntent)
  }

  private fun openRateDialog() {
    setFragmentResultListener(NavigationArgs.REQUEST_RATING) { _, bundle ->
      when (bundle.getParcelable<Operation>(NavigationArgs.RESULT)) {
        Operation.SAVE -> renderSnack(MessageEvent.Info(R.string.textRateSaved))
        Operation.REMOVE -> renderSnack(MessageEvent.Info(R.string.textRateRemoved))
        else -> Timber.w("Unknown result.")
      }
      viewModel.loadUserRating()
    }
    val bundle = RatingsBottomSheet.createBundle(movieId, Type.MOVIE)
    navigateToSafe(R.id.actionMovieDetailsFragmentToRating, bundle)
  }

  private fun openListsDialog() {
    setFragmentResultListener(REQUEST_MANAGE_LISTS) { _, _ -> viewModel.loadListsCount() }
    val bundle = bundleOf(
      ARG_ID to movieId.id,
      ARG_TYPE to Mode.MOVIES.type,
    )
    navigateToSafe(R.id.actionMovieDetailsFragmentToManageLists, bundle)
  }

  fun showStreamingsView(animate: Boolean) {
    with(binding) {
      if (!animate) {
        movieDetailsStreamingsFragment.visible()
        return
      }
      val animation = ConstraintSet().apply {
        clone(movieDetailsMainContent)
        setVisibility(movieDetailsStreamingsFragment.id, View.VISIBLE)
      }
      val transition = AutoTransition().apply {
        interpolator = DecelerateInterpolator(1.5F)
        duration = 200
      }
      TransitionManager.beginDelayedTransition(movieDetailsMainContent, transition)
      animation.applyTo(movieDetailsMainContent)
    }
  }

  fun showCollectionsView(animate: Boolean) {
    with(binding) {
      if (!animate) {
        movieDetailsCollectionsFragment.visible()
        return
      }
      val animation = ConstraintSet().apply {
        clone(movieDetailsMainContent)
        setVisibility(movieDetailsCollectionsFragment.id, View.VISIBLE)
      }
      val transition = AutoTransition().apply {
        interpolator = DecelerateInterpolator(1.5F)
        duration = 200
      }
      TransitionManager.beginDelayedTransition(movieDetailsMainContent, transition)
      animation.applyTo(movieDetailsMainContent)
    }
  }
}
