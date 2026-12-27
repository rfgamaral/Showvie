package com.michaldrabik.ui_my_movies.main

import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.clearFragmentResultListener
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import androidx.viewpager.widget.ViewPager
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.common.OnScrollResetListener
import com.michaldrabik.ui_base.common.OnTabReselectedListener
import com.michaldrabik.ui_base.common.sheets.context_menu.ContextMenuBottomSheet
import com.michaldrabik.ui_base.utilities.extensions.add
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.disableUi
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.enableUi
import com.michaldrabik.ui_base.utilities.extensions.fadeOut
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.navigateToSafe
import com.michaldrabik.ui_base.utilities.extensions.nextPage
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.updateTopMargin
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_my_movies.R
import com.michaldrabik.ui_my_movies.databinding.FragmentFollowedMoviesBinding
import com.michaldrabik.ui_navigation.java.NavigationArgs
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_MOVIE_ID
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class FollowedMoviesFragment :
  BaseFragment<FollowedMoviesViewModel>(R.layout.fragment_followed_movies),
  OnTabReselectedListener {

  companion object {
    private const val TRANSLATION_DURATION = 225L
  }

  override val navigationId = R.id.followedMoviesFragment

  override val viewModel by viewModels<FollowedMoviesViewModel>()
  private val binding by viewBinding(FragmentFollowedMoviesBinding::bind)

  private var searchViewTranslation = 0F
  private var tabsViewTranslation = 0F
  private var currentPage = 0
  internal var isSearching = false
    private set

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    savedInstanceState?.let {
      searchViewTranslation = it.getFloat("ARG_SEARCH_POSITION")
      tabsViewTranslation = it.getFloat("ARG_TABS_POSITION")
      currentPage = it.getInt("ARG_PAGE")
      isSearching = it.getBoolean("ARG_SEARCHING")
    }
  }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
    setupPager()
    setupInsets()

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
    )
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putFloat("ARG_SEARCH_POSITION", searchViewTranslation)
    outState.putFloat("ARG_TABS_POSITION", tabsViewTranslation)
    outState.putInt("ARG_PAGE", currentPage)
    outState.putBoolean("ARG_SEARCHING", isSearching)
  }

  override fun onResume() {
    super.onResume()
    showNavigation()
  }

  override fun onPause() {
    enableUi()
    tabsViewTranslation = binding.followedMoviesTabs.translationY
    searchViewTranslation = binding.followedMoviesSearchView.translationY
    super.onPause()
  }

  override fun onDestroyView() {
    binding.followedMoviesPager.removeOnPageChangeListener(pageChangeListener)
    super.onDestroyView()
  }

  private fun setupView() {
    with(binding) {
      followedMoviesSearchView.run {
        hint = getString(R.string.textSearchFor)
        statsIconVisible = true
        onClick { openMainSearch() }
        onSettingsClickListener = { openSettings() }
        onStatsClickListener = { openStatistics() }
      }
      with(followedMoviesSearchLocalView) {
        bind(isSearching, viewModel::onSearchQuery)
        translationY = tabsViewTranslation
        onCloseClickListener = { exitSearch() }
      }
      followedMoviesModeTabs.run {
        onModeSelected = { mode = it }
        onListsSelected = { navigateTo(R.id.actionNavigateListsFragment) }
        configure(trackingMode, withLists = true)
        selectMovies()
      }
      followedMoviesSearchIcon.run {
        onClick { if (!isSearching) enterSearch() else exitSearch() }
      }

      followedMoviesSearchView.translationY = searchViewTranslation
      followedMoviesTabs.translationY = tabsViewTranslation
      followedMoviesModeTabs.translationY = tabsViewTranslation
      followedMoviesIcons.translationY = tabsViewTranslation
    }
  }

  private fun setupPager() {
    with(binding) {
      followedMoviesPager.run {
        translationY = searchOffset()
        offscreenPageLimit = FollowedPagesAdapter.PAGES_COUNT
        adapter = FollowedPagesAdapter(childFragmentManager, requireContext())
        addOnPageChangeListener(pageChangeListener)
      }
      followedMoviesTabs.setupWithViewPager(followedMoviesPager)
    }
  }

  private fun setupInsets() {
    with(binding) {
      followedMoviesRoot.doOnApplyWindowInsets { _, insets, _, _ ->
        val tabletOffset = if (isTablet) dimenToPx(R.dimen.spaceMedium) else 0
        val statusBarSize = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top + tabletOffset
        followedMoviesSearchView.applyWindowInsetBehaviour(dimenToPx(R.dimen.spaceNormal) + statusBarSize)
        followedMoviesSearchView.updateTopMargin(dimenToPx(R.dimen.spaceMedium) + statusBarSize)
        followedMoviesTabs.updateTopMargin(dimenToPx(R.dimen.myMoviesSearchViewPadding) + statusBarSize)
        followedMoviesModeTabs.updateTopMargin(dimenToPx(R.dimen.collectionTabsMargin) + statusBarSize)
        followedMoviesIcons.updateTopMargin(dimenToPx(R.dimen.myMoviesSearchViewPadding) + statusBarSize)
        followedMoviesSearchLocalView.updateTopMargin(dimenToPx(R.dimen.myMoviesSearchLocalViewPadding) + statusBarSize)
      }
    }
  }

  override fun setupBackPressed() {
    val dispatcher = requireActivity().onBackPressedDispatcher
    dispatcher.addCallback(viewLifecycleOwner) {
      if (isSearching) {
        exitSearch()
      } else {
        isEnabled = false
        activity?.onBackPressed()
      }
    }
  }

  private fun enterSearch() {
    binding.followedMoviesSearchLocalView.open()
    setSearching(true)
  }

  private fun exitSearch() {
    if (!isSearching) return
    binding.followedMoviesSearchLocalView.close()
    setSearching(false)
  }

  private fun setSearching(active: Boolean) {
    isSearching = active
    resetTranslations()
    binding.followedMoviesPager.translationY = searchOffset()
    childFragmentManager.fragments.forEach { (it as? OnScrollResetListener)?.onScrollReset() }
  }

  private fun searchOffset() = if (isSearching) dimenToPx(R.dimen.myMoviesSearchLocalOffset).toFloat() else 0F

  private fun openMainSearch() {
    disableUi()
    hideNavigation()
    with(binding) {
      followedMoviesModeTabs.fadeOut(duration = 200).add(animations)
      followedMoviesTabs.fadeOut(duration = 200).add(animations)
      followedMoviesIcons.fadeOut(duration = 200).add(animations)
      followedMoviesPager
        .fadeOut(duration = 200) {
          super.navigateTo(R.id.actionFollowedMoviesFragmentToSearch, null)
        }.add(animations)
    }
  }

  fun openMovieDetails(movie: Movie) {
    disableUi()
    hideNavigation()
    binding.followedMoviesSearchLocalView.dismissKeyboard()
    binding.followedMoviesRoot
      .fadeOut(150) {
        val bundle = Bundle().apply { putLong(ARG_MOVIE_ID, movie.tmdbId) }
        navigateToSafe(R.id.actionFollowedMoviesFragmentToMovieDetailsFragment, bundle)
      }.add(animations)
  }

  fun openMovieMenu(movie: Movie) {
    setFragmentResultListener(NavigationArgs.REQUEST_ITEM_MENU) { requestKey, _ ->
      if (requestKey == NavigationArgs.REQUEST_ITEM_MENU) {
        viewModel.refreshData()
      }
      clearFragmentResultListener(NavigationArgs.REQUEST_ITEM_MENU)
    }
    val bundle = ContextMenuBottomSheet.createBundle(movie.ids.tmdb)
    navigateToSafe(R.id.actionFollowedMoviesFragmentToItemMenu, bundle)
  }

  private fun openSettings() {
    hideNavigation()
    exitSearch()
    navigateToSafe(R.id.actionFollowedMoviesFragmentToSettingsFragment)
  }

  private fun openStatistics() {
    hideNavigation()
    exitSearch()
    navigateToSafe(R.id.actionFollowedMoviesFragmentToStatisticsFragment)
  }

  override fun onTabReselected() {
    if (view == null) return
    resetTranslations(duration = 0)
    binding.followedMoviesPager.nextPage()
    childFragmentManager.fragments.forEach {
      (it as? OnScrollResetListener)?.onScrollReset()
    }
  }

  fun resetTranslations(duration: Long = TRANSLATION_DURATION) {
    if (view == null) return
    with(binding) {
      arrayOf(
        followedMoviesSearchView,
        followedMoviesTabs,
        followedMoviesModeTabs,
        followedMoviesIcons,
        followedMoviesSearchLocalView,
      ).forEach {
        it
          .animate()
          .translationY(0F)
          .setDuration(duration)
          .add(animations)
          ?.start()
      }
    }
  }

  private fun render(uiState: FollowedMoviesUiState) {
    uiState.isSyncing?.let {
      binding.followedMoviesSearchView.setMdbListProgress(it)
      binding.followedMoviesSearchView.isEnabled = !it
    }
  }

  private val pageChangeListener = object : ViewPager.OnPageChangeListener {
    override fun onPageSelected(position: Int) {
      if (currentPage == position) return

      if (binding.followedMoviesTabs.translationY != 0F) {
        resetTranslations()
        requireView().postDelayed(
          {
            if (view == null) return@postDelayed
            childFragmentManager.fragments.forEach { (it as? OnScrollResetListener)?.onScrollReset() }
          },
          225L,
        )
      }

      currentPage = position
    }

    override fun onPageScrolled(
      position: Int,
      positionOffset: Float,
      positionOffsetPixels: Int,
    ) = Unit

    override fun onPageScrollStateChanged(state: Int) = Unit
  }
}
