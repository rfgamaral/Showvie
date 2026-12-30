package com.michaldrabik.ui_progress.main

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateMargins
import androidx.fragment.app.clearFragmentResultListener
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import androidx.viewpager.widget.ViewPager
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.common.OnScrollResetListener
import com.michaldrabik.ui_base.common.OnSearchClickListener
import com.michaldrabik.ui_base.common.OnShowsMoviesSyncedListener
import com.michaldrabik.ui_base.common.OnTabReselectedListener
import com.michaldrabik.ui_base.common.sheets.context_menu.ContextMenuBottomSheet
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet.Companion.REQUEST_DATE_SELECTION
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet.Companion.RESULT_DATE_SELECTION
import com.michaldrabik.ui_base.common.sheets.date_selection.DateSelectionBottomSheet.Result
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.add
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.enableUi
import com.michaldrabik.ui_base.utilities.extensions.fadeIn
import com.michaldrabik.ui_base.utilities.extensions.fadeOut
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.navigateToSafe
import com.michaldrabik.ui_base.utilities.extensions.nextPage
import com.michaldrabik.ui_base.utilities.extensions.requireParcelable
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_episodes.details.EpisodeDetailsBottomSheet
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.EpisodeBundle
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_navigation.java.NavigationArgs.ACTION_EPISODE_TAB_SELECTED
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_SHOW_ID
import com.michaldrabik.ui_navigation.java.NavigationArgs.REQUEST_EPISODE_DETAILS
import com.michaldrabik.ui_navigation.java.NavigationArgs.REQUEST_ITEM_MENU
import com.michaldrabik.ui_progress.R
import com.michaldrabik.ui_progress.databinding.FragmentProgressMainBinding
import com.michaldrabik.ui_progress.main.adapters.ProgressMainAdapter
import dagger.hilt.android.AndroidEntryPoint
import java.time.ZonedDateTime

@AndroidEntryPoint
class ProgressMainFragment :
  BaseFragment<ProgressMainViewModel>(R.layout.fragment_progress_main),
  OnShowsMoviesSyncedListener,
  OnTabReselectedListener {

  companion object {
    private const val TRANSLATION_DURATION = 225L
  }

  override val navigationId = R.id.progressMainFragment

  override val viewModel by viewModels<ProgressMainViewModel>()
  private val binding by viewBinding(FragmentProgressMainBinding::bind)

  private var adapter: ProgressMainAdapter? = null

  private var tabsTranslation = 0F
  private var currentPage = 0
  internal var isSearching = false
    private set

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    savedInstanceState?.let {
      tabsTranslation = it.getFloat("ARG_TABS_POSITION")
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
      { viewModel.messageFlow.collect { showSnack(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
      doAfterLaunch = { viewModel.loadProgress() },
    )
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putFloat("ARG_TABS_POSITION", tabsTranslation)
    outState.putInt("ARG_PAGE", currentPage)
    outState.putBoolean("ARG_SEARCHING", isSearching)
  }

  override fun onResume() {
    super.onResume()
    showNavigation()
  }

  override fun onPause() {
    enableUi()
    tabsTranslation = binding.progressMainTabs.translationY
    super.onPause()
  }

  override fun onDestroyView() {
    with(binding) {
      progressMainPager.removeOnPageChangeListener(pageChangeListener)
      progressMainPager.adapter = null
    }
    adapter = null
    super.onDestroyView()
  }

  private fun setupView() {
    with(binding) {
      with(progressMainPagerModeTabs) {
        configure(trackingMode)
        filter.run {
          bind(R.string.textFilterShows, isSearching, viewModel::onSearchQuery)
          onOpenClickListener = { enterSearch() }
          onCloseClickListener = { exitSearch() }
        }
        onModeSelected = { mode = it }
        onProfileClick = {
          exitSearch()
          openProfile()
        }
        selectShows()
      }

      progressMainTabs.translationY = tabsTranslation
      progressMainPagerModeTabs.translationY = tabsTranslation
    }
  }

  private fun setupPager() {
    adapter = ProgressMainAdapter(childFragmentManager, requireContext())
    with(binding) {
      progressMainPager.run {
        adapter = this@ProgressMainFragment.adapter
        offscreenPageLimit = ProgressMainAdapter.PAGES_COUNT
        addOnPageChangeListener(pageChangeListener)
      }
      progressMainTabs.setupWithViewPager(progressMainPager)
    }
  }

  private fun setupInsets() {
    with(binding) {
      progressMainRoot.doOnApplyWindowInsets { _, insets, _, _ ->
        val tabletOffset = if (isTablet) dimenToPx(R.dimen.spaceMedium) else 0
        val statusBarSize = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top + tabletOffset
        (progressMainPagerModeTabs.layoutParams as ViewGroup.MarginLayoutParams)
          .updateMargins(top = statusBarSize + dimenToPx(R.dimen.collectionTabsMargin))
        (progressMainTabs.layoutParams as ViewGroup.MarginLayoutParams)
          .updateMargins(top = statusBarSize + dimenToPx(R.dimen.progressSearchViewPadding))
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

  fun openShowDetails(show: Show) {
    with(binding) {
      hideNavigation()
      progressMainRoot
        .fadeOut(150) {
          if (findNavControl()?.currentDestination?.id == R.id.progressMainFragment) {
            val bundle = Bundle().apply { putLong(ARG_SHOW_ID, show.tmdbId) }
            navigateToSafe(R.id.actionProgressFragmentToShowDetailsFragment, bundle)
            exitSearch()
          } else {
            showNavigation()
            progressMainRoot.fadeIn(50).add(animations)
          }
        }.add(animations)
    }
  }

  fun openShowMenu(
    show: Show,
    showPinButtons: Boolean,
  ) {
    setFragmentResultListener(REQUEST_ITEM_MENU) { requestKey, _ ->
      if (requestKey == REQUEST_ITEM_MENU) {
        viewModel.loadProgress()
      }
      clearFragmentResultListener(REQUEST_ITEM_MENU)
    }
    val bundle = ContextMenuBottomSheet.createBundle(show.ids.tmdb, showPinButtons = showPinButtons)
    navigateToSafe(R.id.actionProgressFragmentToItemMenu, bundle)
  }

  fun openEpisodeDetails(
    show: Show,
    episode: Episode,
    season: Season,
  ) {
    setFragmentResultListener(REQUEST_EPISODE_DETAILS) { _, bundle ->
      when {
        bundle.containsKey(ACTION_EPISODE_TAB_SELECTED) -> {
          val selectedEpisode = bundle.requireParcelable<Episode>(ACTION_EPISODE_TAB_SELECTED)
          openEpisodeDetails(show, selectedEpisode, season)
        }
      }
    }
    viewModel.onEpisodeDetails(show, episode)
  }

  fun openDateSelectionDialog(episodeBundle: EpisodeBundle) {
    fun openRateDialogIfNeeded(customDate: ZonedDateTime? = null) {
      viewModel.setWatchedEpisode(episodeBundle, customDate)
    }

    setFragmentResultListener(REQUEST_DATE_SELECTION) { _, bundle ->
      when (val result = bundle.requireParcelable<Result>(RESULT_DATE_SELECTION)) {
        is Result.Now -> openRateDialogIfNeeded()
        is Result.CustomDate -> openRateDialogIfNeeded(result.date)
        is Result.ReleaseDate -> openRateDialogIfNeeded(result.date)
      }
    }
    val options = DateSelectionBottomSheet.createBundle(episodeBundle.episode.firstAired)
    navigateToSafe(R.id.actionProgressFragmentToDateSelection, options)
  }

  private fun enterSearch() {
    isSearching = true
    resetTranslations()
    binding.progressMainPagerModeTabs.filter.open()
    childFragmentManager.fragments.forEach { (it as? OnSearchClickListener)?.onEnterSearch() }
  }

  private fun exitSearch() {
    isSearching = false
    resetTranslations()
    binding.progressMainPagerModeTabs.filter.close()
    childFragmentManager.fragments.forEach { (it as? OnSearchClickListener)?.onExitSearch() }
  }

  fun toggleCalendarMode() {
    exitSearch()
    onScrollReset()
    resetTranslations()
    viewModel.toggleCalendarMode()
  }

  override fun onShowsMoviesSyncFinished() = viewModel.loadProgress()

  override fun onTabReselected() {
    if (view == null) return
    resetTranslations(duration = 0)
    binding.progressMainPager.nextPage()
    onScrollReset()
  }

  fun resetTranslations(duration: Long = TRANSLATION_DURATION) {
    if (view == null) return
    with(binding) {
      arrayOf(
        progressMainTabs,
        progressMainPagerModeTabs,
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

  private fun onScrollReset() =
    childFragmentManager.fragments.forEach { (it as? OnScrollResetListener)?.onScrollReset() }

  private fun render(uiState: ProgressMainUiState) {
    binding.progressMainPagerModeTabs.setSyncing(uiState.isSyncing)
  }

  private fun handleEvent(event: Event<*>) {
    when (event) {
      is OpenEpisodeDetails -> {
        val bundle = EpisodeDetailsBottomSheet.createBundle(
          showIds = event.show.ids,
          episode = event.episode,
          seasonEpisodesIds = null,
          isWatched = event.isWatched,
          showTabs = true,
        )
        navigateToSafe(R.id.actionProgressFragmentToEpisodeDetails, bundle)
      }
    }
  }

  private val pageChangeListener = object : ViewPager.OnPageChangeListener {
    override fun onPageSelected(position: Int) {
      if (currentPage == position) return

      if (binding.progressMainTabs.translationY != 0F) {
        resetTranslations()
        requireView().postDelayed({ if (view != null) onScrollReset() }, TRANSLATION_DURATION)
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
