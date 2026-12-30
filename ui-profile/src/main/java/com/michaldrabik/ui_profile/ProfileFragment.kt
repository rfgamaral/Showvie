package com.michaldrabik.ui_profile

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.MarginLayoutParams
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade
import com.michaldrabik.common.Mode.MOVIES
import com.michaldrabik.common.Mode.SHOWS
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.mdblist.MdbListStatus
import com.michaldrabik.ui_base.mdblist.showUploadReview
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.add
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.fadeIn
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openMdbListSignIn
import com.michaldrabik.ui_base.utilities.extensions.openWebUrl
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_profile.databinding.FragmentProfileBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ProfileFragment : BaseFragment<ProfileViewModel>(R.layout.fragment_profile) {

  companion object {
    private const val MDBLIST_URL = "https://mdblist.com"
    private const val MIN_ROW_WIDTH = 250
  }

  override val navigationId = R.id.profileFragment

  override val viewModel by viewModels<ProfileViewModel>()
  private val binding by viewBinding(FragmentProfileBinding::bind)

  @Inject lateinit var session: MdbListSession

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
    setupInsets()

    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      { viewModel.eventFlow.collect { handleEvent(it) } },
      doAfterLaunch = { viewModel.load() },
    )
  }

  override fun onResume() {
    super.onResume()
    hideNavigation()
  }

  private fun setupView() {
    with(binding) {
      val background = requireContext().colorFromAttr(android.R.attr.windowBackground)
      profileBackdropFade.background = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
          ColorUtils.setAlphaComponent(background, 100),
          ColorUtils.setAlphaComponent(background, 140),
          background,
        ),
      )
      profileBackButton.onClick { activity?.onBackPressed() }
      profileSettingsButton.onClick { navigateTo(R.id.actionProfileFragmentToSettingsFragment) }
      profileShows.visibleIf(SHOWS in trackingMode.tabs)
      profileShows.onClick { navigateTo(R.id.actionProfileFragmentToStatisticsFragment) }
      profileMovies.visibleIf(MOVIES in trackingMode.tabs)
      profileMovies.onClick { navigateTo(R.id.actionProfileFragmentToStatisticsMoviesFragment) }
      if (resources.configuration.run { screenWidthDp / fontScale } < MIN_ROW_WIDTH) {
        profileShowsIcon.gone()
        profileMoviesIcon.gone()
        profileSyncRow.removeView(profileSyncAction)
        profileSyncTexts.addView(profileSyncAction)
        profileSyncAction.updateLayoutParams<MarginLayoutParams> {
          marginStart = 0
          topMargin = resources.getDimensionPixelSize(R.dimen.spaceSmall)
        }
      }
    }
  }

  private fun setupInsets() {
    with(binding) {
      val headerPadding = profileHeader.paddingTop
      profileRoot.doOnApplyWindowInsets { view, insets, padding, _ ->
        val inset = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.updatePadding(bottom = padding.bottom + inset.bottom)
        profileHeader.updatePadding(top = headerPadding + inset.top)
        profileToolbar.updatePadding(top = inset.top)
      }
    }
  }

  private fun handleEvent(event: Event<*>) {
    when (event) {
      is ProfileUiEvent.ReviewUpload -> requireContext().showUploadReview(event.review)
    }
  }

  private fun render(uiState: ProfileUiState) {
    renderHeader(uiState)
    renderSync(uiState)
  }

  private fun renderHeader(uiState: ProfileUiState) {
    val account = uiState.account
    val user = uiState.profile?.user
    with(binding) {
      profileBackdropFade.visibleIf(uiState.backdrop != null)
      Glide
        .with(this@ProfileFragment)
        .load(uiState.backdrop)
        .transform(CenterCrop())
        .transition(withCrossFade(300))
        .into(profileBackdrop)

      profileAvatar.bind(account)
      profileName.text = account?.name ?: getString(R.string.textProfile)
      profileUsername.visibleIf(account != null)
      profileUsername.text = when (val joined = user?.date_joined?.take(4)) {
        null -> getString(R.string.textProfileUsername, account?.username)
        else -> getString(R.string.textProfileJoined, account?.username, joined)
      }
      val followers = user?.followers_count
      val following = user?.following_count
      if (followers == null || following == null) {
        profileFollowers.visibleIf(false, gone = account == null)
      } else {
        val text = resources.getQuantityString(R.plurals.textProfileFollowers, followers, followers)
        profileFollowers.text = getString(R.string.textProfileFollowing, text, following)
        profileFollowers.fadeIn().add(animations)
      }
      if (account != null) {
        profileHeader.onClick { openWebUrl("$MDBLIST_URL/@${account.username}") }
      } else {
        profileHeader.setOnClickListener(null)
        profileHeader.isClickable = false
      }
    }
  }

  private fun renderSync(uiState: ProfileUiState) {
    val isConnected = uiState.account != null
    with(binding) {
      profileSync.visibleIf(isConnected || session.isConfigured)
      profileSyncAction.visibleIf(isConnected)
      profileSyncArrow.visibleIf(!isConnected)
      if (isConnected) {
        profileSync.setOnClickListener(null)
        profileSync.isClickable = false
        profileSyncTitle.setText(R.string.textMdbListSync)
        renderSyncStatus(uiState.status)
      } else {
        profileSync.onClick { openMdbListSignIn(session, ::showSnack) }
        profileSyncTitle.setText(R.string.textSettingsMdbListAuthorizeTitle)
        profileSyncStatus.setText(R.string.textMdbListSyncDescription)
      }
    }
  }

  private fun renderSyncStatus(status: MdbListStatus?) {
    val sync = status?.sync
    val text = when {
      status == null -> ""
      sync != null -> sync.step ?: getString(R.string.textMdbListSyncRunning)
      !status.isOnline -> getString(R.string.textMdbListOffline)
      status.limitedUntil != null -> getString(R.string.textMdbListLimit, status.limitedUntil)
      status.isUploadChanged -> getString(R.string.textMdbListChanged)
      status.isFailed -> getString(R.string.textMdbListFailed)
      status.hasPendingUploads -> getString(R.string.textMdbListPending)
      status.lastSync != null -> getString(R.string.textMdbListSyncLastTimestamp, status.lastSync)
      else -> getString(R.string.textMdbListWaiting)
    }
    with(binding) {
      if (profileSyncStatus.text.toString() != text) profileSyncStatus.text = text
      profileSyncProgress.visibleIf(sync != null)
      profileSyncButton.visibleIf(status != null && sync == null, gone = false)
      if (status == null || sync != null) return
      profileSyncButton.isEnabled = status.isOnline && status.limitedUntil == null
      val (label, action) = when {
        !profileSyncButton.isEnabled -> R.string.textMdbListSyncStart to viewModel::startSync
        status.isUploadChanged -> R.string.textMdbListSyncReview to viewModel::reviewUpload
        status.isFailed -> R.string.textMdbListSyncRetry to viewModel::startSync
        else -> R.string.textMdbListSyncStart to viewModel::startSync
      }
      profileSyncButton.setText(label)
      profileSyncButton.onClick { action() }
    }
  }
}
