package com.michaldrabik.showly2.ui.main

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.view.ViewGroup.MarginLayoutParams
import android.view.animation.DecelerateInterpolator
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.os.BundleCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.work.WorkManager
import com.michaldrabik.common.Mode
import com.michaldrabik.common.Mode.MOVIES
import com.michaldrabik.common.Mode.SHOWS
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.ActivityMainBinding
import com.michaldrabik.showly2.ui.BaseActivity
import com.michaldrabik.showly2.ui.main.delegates.MainTipsDelegate
import com.michaldrabik.showly2.ui.main.delegates.TipsDelegate
import com.michaldrabik.showly2.ui.onboarding.OnboardingDialog
import com.michaldrabik.showly2.ui.views.softenLightShadow
import com.michaldrabik.showly2.ui.whatsnew.WhatsNewBottomSheet
import com.michaldrabik.showly2.utilities.deeplink.DeepLinkSource
import com.michaldrabik.ui_base.common.OnShowsMoviesSyncedListener
import com.michaldrabik.ui_base.common.OnTabReselectedListener
import com.michaldrabik.ui_base.common.sheets.ratings.QuickRatings
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsListBottomSheet
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsListItem
import com.michaldrabik.ui_base.events.Event
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListQuickSyncSuccess
import com.michaldrabik.ui_base.events.MdbListStatusLocal
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncResult
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.events.RatingRemindersChanged
import com.michaldrabik.ui_base.events.ReloadData
import com.michaldrabik.ui_base.events.ShowsMoviesSyncComplete
import com.michaldrabik.ui_base.fcm.NotificationChannel
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.mdblist.showUploadReview
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.sync.ShowsMoviesSyncWorker
import com.michaldrabik.ui_base.utilities.ModeHost
import com.michaldrabik.ui_base.utilities.NavigationHost
import com.michaldrabik.ui_base.utilities.SnackbarHost
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.fadeIn
import com.michaldrabik.ui_base.utilities.extensions.fadeOut
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openWebUrl
import com.michaldrabik.ui_base.utilities.extensions.optionalParcelable
import com.michaldrabik.ui_base.utilities.extensions.requireParcelable
import com.michaldrabik.ui_base.utilities.extensions.showErrorSnackbar
import com.michaldrabik.ui_base.utilities.extensions.showInfoSnackbar
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_navigation.java.NavigationArgs
import com.michaldrabik.ui_settings.helpers.AppLanguage
import com.michaldrabik.ui_settings.sections.developer.SettingsDeveloperFragment
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class MainActivity :
  BaseActivity(),
  SnackbarHost,
  NavigationHost,
  ModeHost,
  TipsDelegate by MainTipsDelegate() {

  companion object {
    private const val NAVIGATION_TRANSITION_DURATION_MS = 250L
    private const val ARG_NAVIGATION_VISIBLE = "ARG_NAVIGATION_VISIBLE"
    private const val ARG_MENU_ITEM = "ARG_MENU_ITEM"
    private const val TAG_RATINGS = "TAG_RATINGS"
    private const val RATING_TITLE = "rating_title"
    private const val RETURN_TO_RATINGS = "return_to_ratings"
  }

  private val viewModel by viewModels<MainViewModel>()
  private lateinit var binding: ActivityMainBinding
  private var isOpeningRatings = false

  private val navigationHeight by lazy { dimenToPx(R.dimen.bottomNavigationHeight) }
  private val navigationPadding by lazy { dimenToPx(R.dimen.spaceMedium) }
  private val reminderHeight
    get() = with(binding.ratingReminderView) {
      if (isVisible) height.coerceAtLeast(minimumHeight) + dimenToPx(R.dimen.spaceSmall) else 0
    }
  private val decelerateInterpolator by lazy { DecelerateInterpolator(2F) }

  @Inject lateinit var workManager: WorkManager
  @Inject lateinit var quickRatings: QuickRatings
  @Inject lateinit var eventsManager: EventsManager
  @Inject lateinit var session: MdbListSession
  @Inject lateinit var uploads: MdbListUploads
  @Inject lateinit var settingsRepository: SettingsRepository
  @Inject lateinit var networkStatusProvider: NetworkStatusProvider

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      NotificationChannel.register(this)
    }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(
        lightScrim = ContextCompat.getColor(this, R.color.colorWhiteTranslucentMedium),
        darkScrim = ContextCompat.getColor(this, R.color.colorBlackTranslucentMedium),
      ),
    )

    binding = ActivityMainBinding.inflate(layoutInflater)
    setContentView(binding.root)

    registerTipsDelegate(viewModel, binding)

    setupOnboarding()
    setupWhatsNew()
    setupViewModel()
    setupNavigation()
    setupView()
    setupNetworkObserver()

    restoreState(savedInstanceState)
    handleIntent(intent, handleShortcut = savedInstanceState == null)
  }

  override fun onStart() {
    super.onStart()
    viewModel.loadRatingReminders()
    viewModel.checkMdbListOnOpen()
    ShowsMoviesSyncWorker.schedule(workManager)
  }

  override fun onResume() {
    super.onResume()
    setupBackPressed()
  }

  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(
    intent: Intent?,
    handleShortcut: Boolean = true,
  ) {
    val url = intent?.dataString
    if (url != null && MdbListSession.isCallback(url)) {
      intent.data = null
      viewModel.connectMdbList(url)
      return
    }
    if (handleShortcut) {
      handleAppShortcut(intent)
      handleNotification(intent?.extras) { hideNavigation(false) }
    }
    handleDeepLink(intent)
  }

  override fun onDestroy() {
    lifecycle.removeObserver(networkStatusProvider)
    super.onDestroy()
  }

  private fun setupViewModel() {
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        launch { viewModel.uiState.collect { render(it) } }
        launch { eventsManager.events.collect { handleEvent(it) } }
        launch { viewModel.ratingReminders.collect { renderRatingReminder() } }
        launch { quickRatings.pending.collect { openQuickRatings() } }
        launch { offerExistingData() }
      }
    }
    viewModel.initialize()
    viewModel.refreshMdbListSyncSchedule()
    viewModel.refreshBackupExportSchedule()
  }

  private fun setupView() {
    with(binding) {
      root.doOnApplyWindowInsets { view, insets, _, _ ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        view.updatePadding(left = bars.left, right = bars.right)
      }
      bottomNavigationWrapper.doOnApplyWindowInsets { _, insets, _, margins ->
        val inset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
        bottomNavigationWrapper.updateLayoutParams<MarginLayoutParams> {
          bottomMargin = margins.bottom + inset
        }
      }
      bottomMenuView.trackingMode = trackingMode
      bottomMenuView.onItemSelected = ::selectMenuItem
      bottomMenuView.onModeSelected = { setMode(it) }
      bottomSearchButton.softenLightShadow()
      bottomSearchButton.clipToOutline = true
      bottomSearchButton.onClick {
        if (!bottomMenuView.isEnabled) return@onClick
        hideNavigation(true)
        openSearch()
      }
      viewMask.onClick { /* NOOP */ }
    }
    setupStatusBar()
    setupRatings()
    setupRatingReminder()
  }

  private fun setupRatings() {
    supportFragmentManager.setFragmentResultListener(RatingsListBottomSheet.REQUEST_OPEN_TITLE, this) { _, result ->
      val items = BundleCompat.getParcelableArrayList(result, NavigationArgs.ARG_LIST, RatingsListItem::class.java)
      viewModel.pendingRatings = items
      findNavControl()?.currentBackStackEntry?.savedStateHandle?.set(RETURN_TO_RATINGS, true)
      openRatingTitle(result.requireParcelable(NavigationArgs.ARG_OPTIONS))
    }
    supportFragmentManager.setFragmentResultListener(NavigationArgs.REQUEST_RATING, this) { _, bundle ->
      val count = bundle.getInt(NavigationArgs.ARG_COUNT)
      val message = if (count > 1) R.string.textRatingsSaved else R.string.textRateSaved
      provideSnackbarLayout().showInfoSnackbar(getString(message))
      lifecycleScope.launch { eventsManager.sendEvent(ReloadData) }
    }
    val callbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
      override fun onFragmentAttached(
        manager: FragmentManager,
        fragment: Fragment,
        context: Context,
      ) {
        if (fragment.tag == TAG_RATINGS) isOpeningRatings = false
      }

      override fun onFragmentDetached(
        manager: FragmentManager,
        fragment: Fragment,
      ) {
        if (fragment.tag == TAG_RATINGS) binding.root.post { openQuickRatings() }
      }
    }
    supportFragmentManager.registerFragmentLifecycleCallbacks(callbacks, false)
  }

  private fun setupRatingReminder() {
    with(binding) {
      ratingReminderView.onTitleClick = {
        val items = reminderItems()
        val single = items.singleOrNull()
        when {
          single == null -> openRatings(items)
          ratingTitle() == null -> openRatingTitle(single.prompt)
          else -> {
            val movie = single.prompt.type == RatingType.MOVIE
            val scroll = if (movie) R.id.movieDetailsMainLayout else R.id.showDetailsMainLayout
            navigationHost.findViewById<NestedScrollView>(scroll)?.smoothScrollTo(0, 0)
          }
        }
      }
      ratingReminderView.onRateClick = { openRatings(reminderItems()) }
      ratingReminderView.onDismissClick = {
        val undo = viewModel.dismissRatingReminders(reminderItems().map { it.prompt })
        renderRatingReminder()
        provideSnackbarLayout().showInfoSnackbar(
          getString(R.string.textRatingDismissed),
          actionText = R.string.textRatingUndo,
          length = 5200,
        ) {
          undo()
          renderRatingReminder()
        }
      }
      ratingReminderView.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
        if (bottom - top != oldBottom - oldTop) updateReminderInsets()
      }
      ViewCompat.setOnApplyWindowInsetsListener(navigationHost) { _, insets ->
        val bars = WindowInsetsCompat.Type.systemBars()
        WindowInsetsCompat
          .Builder(insets)
          .setInsets(bars, Insets.add(insets.getInsets(bars), Insets.of(0, 0, 0, reminderHeight)))
          .build()
      }
    }
    findNavControl()?.addOnDestinationChangedListener { controller, _, _ ->
      val entry = controller.currentBackStackEntry
      if (entry?.savedStateHandle?.remove<Boolean>(RETURN_TO_RATINGS) == true) {
        val items = viewModel.pendingRatings.orEmpty()
        viewModel.pendingRatings = null
        binding.root.post { openRatings(items) }
      }
      renderRatingReminder()
    }
  }

  private fun openRatingTitle(prompt: RatingPrompt) {
    val movie = prompt.type == RatingType.MOVIE
    val action = if (movie) R.id.actionNavigateMovieDetailsFragment else R.id.actionNavigateShowDetailsFragment
    val key = if (movie) NavigationArgs.ARG_MOVIE_ID else NavigationArgs.ARG_SHOW_ID
    val args = Bundle().apply {
      putLong(key, (prompt.showId ?: prompt.id).id)
      putParcelable(RATING_TITLE, prompt)
    }
    findNavControl()?.navigate(action, args)
  }

  private fun ratingTitle() =
    findNavControl()?.currentBackStackEntry?.arguments?.optionalParcelable<RatingPrompt>(RATING_TITLE)

  private fun reminderItems(): List<RatingsListItem> {
    val title = ratingTitle()
    if (title == null && !binding.bottomMenuView.isEnabled) return emptyList()
    val all = viewModel.ratingReminders.value
    if (title == null) return all.map { RatingsListItem(it) }
    return viewModel.pendingRatings?.filter { it.prompt.matches(title) }
      ?: all.filter { it.matches(title) }.map { RatingsListItem(it) }
  }

  private fun renderRatingReminder() {
    val items = reminderItems()
    with(binding) {
      if (items.isNotEmpty()) ratingReminderView.bind(items.map { it.prompt })
      ratingReminderView.visibleIf(items.isNotEmpty())
      updateReminderInsets()
    }
  }

  private fun updateReminderInsets() {
    with(binding) {
      val menuHeight = if (bottomMenuView.isEnabled) navigationHeight + navigationPadding else 0
      snackbarHost.translationY = -(menuHeight + reminderHeight).toFloat()
      ViewCompat.requestApplyInsets(navigationHost)
    }
  }

  private fun openQuickRatings() {
    val isStarted = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    if (isStarted && !isRatingsOpen()) openRatings(quickRatings.takePending().map { RatingsListItem(it) })
  }

  private fun isRatingsOpen() = isOpeningRatings || supportFragmentManager.findFragmentByTag(TAG_RATINGS) != null

  private fun openRatings(items: List<RatingsListItem>) {
    if (items.isEmpty() || isRatingsOpen() || supportFragmentManager.isStateSaved) return
    val sheet = items.singleOrNull()?.let { RatingsBottomSheet.create(it) } ?: RatingsListBottomSheet.create(items)
    isOpeningRatings = true
    sheet.show(supportFragmentManager, TAG_RATINGS)
  }

  private fun setupStatusBar() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    val isLight = controller.isAppearanceLightStatusBars
    with(binding) {
      root.viewTreeObserver.addOnGlobalLayoutListener {
        root.post {
          controller.isAppearanceLightStatusBars = isLight && !viewMask.isVisible && !tutorialView.isVisible
        }
      }
    }
  }

  @OptIn(FlowPreview::class)
  private fun setupNetworkObserver() {
    lifecycle.addObserver(networkStatusProvider)
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        launch {
          networkStatusProvider.status
            .debounce(3.seconds)
            .collect {
              binding.statusView.visibleIf(!it)
              binding.statusView.text = getString(R.string.errorNoInternetConnection)
            }
        }
      }
    }
  }

  private fun setupNavigation() {
    findNavControl()?.run {
      val graph = navInflater.inflate(R.navigation.navigation_graph).apply {
        val destination = when (viewModel.mode) {
          SHOWS -> R.id.progressMainFragment
          MOVIES -> R.id.progressMoviesMainFragment
          else -> throw IllegalStateException()
        }
        setStartDestination(destination)
      }
      setGraph(graph, Bundle.EMPTY)
    }
  }

  private fun selectMenuItem(itemId: Int) {
    if (binding.bottomMenuView.selectedItemId == itemId) {
      doForFragments { (it as? OnTabReselectedListener)?.onTabReselected() }
      return
    }

    val target = getMenuAction(itemId) ?: error("Invalid menu item.")
    findNavControl()?.navigate(target)
    binding.bottomMenuView.selectedItemId = itemId
    showNavigation(true)
  }

  private fun setupBackPressed() {
    with(binding) {
      onBackPressedDispatcher.addCallback(this@MainActivity) {
        if (tutorialView.isVisible) {
          tutorialView.fadeOut()
          return@addCallback
        }
        findNavControl()?.run {
          when (currentDestination?.id) {
            R.id.discoverFragment,
            R.id.discoverMoviesFragment,
            R.id.followedShowsFragment,
            R.id.followedMoviesFragment,
            R.id.listsFragment,
            -> {
              selectMenuItem(R.id.menuProgress)
            }
            else -> {
              remove()
              super.onBackPressed()
            }
          }
        }
      }
    }
  }

  override fun hideNavigation(animate: Boolean) {
    with(binding) {
      hideAllTips()
      bottomMenuView.isEnabled = false
      if (ratingTitle() != null) {
        bottomNavigationWrapper.animate().cancel()
        bottomNavigationWrapper.alpha = 1F
        bottomNavigationWrapper.translationY = 0F
        bottomMenuView.gone()
        bottomSearchButton.gone()
        renderRatingReminder()
        return
      }
      snackbarHost.translationY = 0F
      bottomNavigationWrapper
        .animate()
        .alpha(0F)
        .translationY(navigationHeight.toFloat() / 2)
        .setDuration(if (animate) NAVIGATION_TRANSITION_DURATION_MS else 0)
        .setInterpolator(decelerateInterpolator)
        .withEndAction {
          bottomMenuView.gone()
          bottomSearchButton.gone()
          ratingReminderView.gone()
          updateReminderInsets()
        }.start()
      ViewCompat.requestApplyInsets(navigationHost)
    }
  }

  override fun showNavigation(animate: Boolean) {
    with(binding) {
      showAllTips()
      bottomMenuView.visible()
      bottomSearchButton.visible()
      bottomMenuView.isEnabled = true
      renderRatingReminder()
      viewModel.loadRatingReminders()
      bottomNavigationWrapper
        .animate()
        .alpha(1F)
        .translationY(0F)
        .setDuration(if (animate) NAVIGATION_TRANSITION_DURATION_MS else 0)
        .setInterpolator(decelerateInterpolator)
        .start()
    }
  }

  override fun navigateToDiscover() {
    binding.bottomMenuView.isEnabled = true
    selectMenuItem(R.id.menuDiscover)
  }

  override fun setMode(
    mode: Mode,
    force: Boolean,
  ) {
    if (mode !in trackingMode.tabs) return
    if (force || viewModel.mode != mode) {
      viewModel.mode = mode
      val target = getMenuAction(binding.bottomMenuView.selectedItemId) ?: return
      findNavControl()?.navigate(target)
    }
  }

  override fun getMode() = viewModel.mode

  override val trackingMode get() = settingsRepository.trackingMode

  private fun render(uiState: MainUiState) {
    with(binding) {
      uiState.run {
        isLoading.let {
          mainProgress.visibleIf(it)
        }
        showMask.let {
          viewMask.visibleIf(it)
        }
        isInitialRun?.let {
          if (it.consume() == true) {
            showOnboarding(initial = true)
          }
        }
        showWhatsNew?.let { event ->
          event.consume()?.let {
            openWhatsNew(WhatsNewBottomSheet.create(it))
          }
        }
        initialLanguage?.let { event ->
          event.consume()?.let {
            showWelcomeLanguageDialog(it)
          }
        }
        val onboarding = supportFragmentManager.findFragmentByTag(OnboardingDialog.TAG) as? OnboardingDialog
        val result = connection?.consume()
        onboarding?.onMdbListState(isLoading, result)
        result?.let { connected ->
          if (connected) {
            provideSnackbarLayout().showInfoSnackbar(getString(R.string.textMdbListLoginSuccess))
          } else if (onboarding == null) {
            provideSnackbarLayout().showErrorSnackbar(getString(R.string.errorMdbListAuthorization))
          }
        }
        openLink?.let { event ->
          event.consume()?.let { bundle ->
            when {
              bundle.show != null -> openTitle(bundle.show.tmdbId, isShow = true, season = bundle.season)
              bundle.movie != null -> openTitle(bundle.movie.tmdbId, isShow = false)
              else -> provideSnackbarLayout().showErrorSnackbar(getString(R.string.errorGeneral))
            }
          }
        }
      }
    }
  }

  private fun setupOnboarding() {
    supportFragmentManager.setFragmentResultListener(SettingsDeveloperFragment.REQUEST_ONBOARDING, this) { _, _ ->
      showOnboarding(initial = false)
    }
    supportFragmentManager.setFragmentResultListener(OnboardingDialog.COMPLETE, this) { _, result ->
      viewModel.mode = trackingMode.first
      binding.bottomMenuView.trackingMode = trackingMode
      binding.bottomMenuView.selectedItemId = R.id.menuProgress
      setupNavigation()
      navigateToDiscover()
      if (result.getBoolean(OnboardingDialog.INITIAL)) viewModel.checkInitialLanguage()
    }
  }

  private fun showOnboarding(initial: Boolean) {
    if (supportFragmentManager.findFragmentByTag(OnboardingDialog.TAG) != null) return
    val dialog = OnboardingDialog()
    dialog.arguments = bundleOf(OnboardingDialog.INITIAL to initial)
    dialog.show(supportFragmentManager, OnboardingDialog.TAG)
  }

  private fun setupWhatsNew() {
    supportFragmentManager.setFragmentResultListener(SettingsDeveloperFragment.REQUEST_WHATS_NEW, this) { _, _ ->
      openWhatsNew(WhatsNewBottomSheet.createForDeveloper())
    }
  }

  private fun openWhatsNew(sheet: WhatsNewBottomSheet) {
    sheet.show(supportFragmentManager, WhatsNewBottomSheet.TAG)
  }

  private fun showWelcomeLanguageDialog(language: AppLanguage) {
    with(binding.welcomeLanguageView) {
      setLanguage(language)
      fadeIn()
      onYesClick = {
        viewModel.setLanguage(language)
        fadeOut()
        showMask(false)
      }
      onNoClick = {
        viewModel.setLanguage(AppLanguage.ENGLISH)
        fadeOut()
        showMask(false)
      }
    }
    showMask(true)
  }

  private fun showMask(show: Boolean) {
    binding.viewMask.visibleIf(show)
    if (!show) viewModel.clearMask()
  }

  @SuppressLint("MissingSuperCall")
  override fun onSaveInstanceState(outState: Bundle) {
    outState.putInt(ARG_MENU_ITEM, binding.bottomMenuView.selectedItemId)
    outState.putBoolean(ARG_NAVIGATION_VISIBLE, binding.bottomMenuView.isEnabled)
    super.onSaveInstanceState(outState)
  }

  private fun restoreState(savedInstanceState: Bundle?) {
    if (savedInstanceState == null) return
    binding.bottomMenuView.selectedItemId = savedInstanceState.getInt(ARG_MENU_ITEM, R.id.menuProgress)
    if (!savedInstanceState.getBoolean(ARG_NAVIGATION_VISIBLE, true)) hideNavigation(true)
  }

  private fun doForFragments(action: (Fragment) -> Unit) {
    findNavControl()?.currentDestination?.id?.let {
      val navHost = supportFragmentManager.findFragmentById(R.id.navigationHost)
      navHost?.childFragmentManager?.primaryNavigationFragment?.let { action(it) }
    }
  }

  private suspend fun offerExistingData() {
    uploads.firstReview()?.let { showUploadReview(it) }
  }

  private suspend fun handleEvent(event: Event) {
    when (event) {
      is ShowsMoviesSyncComplete -> {
        if (event.count > 0) {
          doForFragments { (it as? OnShowsMoviesSyncedListener)?.onShowsMoviesSyncFinished() }
        }
        viewModel.refreshAnnouncements()
      }
      is RatingRemindersChanged -> {
        viewModel.forgetRatings(event.rated)
        renderRatingReminder()
        viewModel.loadRatingReminders()
      }
      MdbListSyncSuccess -> offerExistingData()
      MdbListSyncError -> viewModel.loadRatingReminders()
      is MdbListSyncResult -> {
        if (findNavControl()?.currentDestination?.id == R.id.profileFragment) return
        val message = getString(event.message)
        with(provideSnackbarLayout()) { if (event.isError) showErrorSnackbar(message) else showInfoSnackbar(message) }
      }
      is MdbListStatusLocal -> {
        provideSnackbarLayout().showInfoSnackbar(getString(R.string.textMdbListStatusLocal))
      }
      is MdbListQuickSyncSuccess -> {
        offerExistingData()
        val message = resources.getQuantityString(R.plurals.textMdbListQuickSyncComplete, event.count, event.count)
        provideSnackbarLayout().showInfoSnackbar(message)
      }
      is MdbListSyncAuthError -> {
        provideSnackbarLayout().showErrorSnackbar(getString(R.string.errorMdbListAuthorization))
      }
      else -> {
        Timber.d("Event ignored. Noop.")
      }
    }
  }

  private fun handleAppShortcut(intent: Intent?) {
    when {
      intent == null -> {
        return
      }

      intent.extras?.containsKey("extraShortcutProgress") == true -> {
        selectMenuItem(R.id.menuProgress)
      }

      intent.extras?.containsKey("extraShortcutDiscover") == true -> {
        selectMenuItem(R.id.menuDiscover)
      }

      intent.extras?.containsKey("extraShortcutCollection") == true -> {
        selectMenuItem(R.id.menuCollection)
      }

      intent.extras?.containsKey("extraShortcutSearch") == true -> {
        openSearch()
      }
    }
  }

  private fun getMenuAction(itemId: Int) =
    when (itemId) {
      R.id.menuProgress -> getMenuProgressAction()
      R.id.menuDiscover -> getMenuDiscoverAction()
      R.id.menuCollection -> getMenuCollectionAction()
      else -> null
    }

  private fun getMenuDiscoverAction() =
    when (viewModel.mode) {
      SHOWS -> R.id.actionNavigateDiscoverFragment
      MOVIES -> R.id.actionNavigateDiscoverMoviesFragment
    }

  private fun getMenuCollectionAction() =
    when (viewModel.mode) {
      SHOWS -> R.id.actionNavigateFollowedShowsFragment
      MOVIES -> R.id.actionNavigateFollowedMoviesFragment
    }

  private fun getMenuProgressAction(): Int =
    when (viewModel.mode) {
      SHOWS -> R.id.actionNavigateProgressFragment
      MOVIES -> R.id.actionNavigateProgressMoviesFragment
    }

  private fun handleDeepLink(intent: Intent?) {
    val uri = intent?.data ?: return
    if (uri.scheme != "https" || uri.userInfo != null || uri.port !in setOf(-1, 443)) return
    val source = DeepLinkSource.parse(uri.host, uri.pathSegments) ?: return
    intent.data = null
    if (source.requiresAccount && !session.isAuthorized()) {
      openWebUrl(uri.toString()) ?: provideSnackbarLayout().showErrorSnackbar(getString(R.string.errorCouldNotFindApp))
    } else {
      viewModel.openDeepLink(source)
    }
  }

  override fun findNavControl() = findNavHostFragment()?.findNavController()

  override fun provideSnackbarLayout(): ViewGroup = binding.snackbarHost
}
