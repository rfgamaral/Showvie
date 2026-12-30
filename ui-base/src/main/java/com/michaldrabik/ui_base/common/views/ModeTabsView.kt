package com.michaldrabik.ui_base.common.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isInvisible
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.michaldrabik.common.Mode
import com.michaldrabik.common.Mode.MOVIES
import com.michaldrabik.common.Mode.SHOWS
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewModeTabsBinding
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ModeTabsView : LinearLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  @Inject lateinit var session: MdbListSession

  private val binding = ViewModeTabsBinding.inflate(LayoutInflater.from(context), this)
  private val tabsShift = resources.getDimension(R.dimen.tabsFilterTabsShift)
  private var accountJob: Job? = null

  val filter: TabsFilterView get() = binding.viewTabsFilter

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    orientation = HORIZONTAL
    clipChildren = false

    with(binding) {
      viewMovies.onClick { onModeSelected?.invoke(MOVIES) }
      viewShows.onClick { onModeSelected?.invoke(SHOWS) }
      viewLists.onClick { onListsSelected?.invoke() }
      viewProfile.onClick { onProfileClick?.invoke() }
      viewTabsFilter.onProgressListener = { moveTabs(it) }
    }
  }

  var onModeSelected: ((Mode) -> Unit)? = null
  var onListsSelected: (() -> Unit)? = null
  var onProfileClick: (() -> Unit)? = null

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    accountJob = findViewTreeLifecycleOwner()?.lifecycleScope?.launch {
      session.account.collect { binding.viewProfileAvatar.bind(it) }
    }
  }

  override fun onDetachedFromWindow() {
    accountJob?.cancel()
    super.onDetachedFromWindow()
  }

  fun selectShows() {
    with(binding) {
      viewShows.setTextColor(context.colorFromAttr(R.attr.textColorTabSelected))
      viewMovies.setTextColor(context.colorFromAttr(R.attr.textColorTab))
      viewLists.setTextColor(context.colorFromAttr(R.attr.textColorTab))
    }
  }

  fun selectMovies() {
    with(binding) {
      viewShows.setTextColor(context.colorFromAttr(R.attr.textColorTab))
      viewMovies.setTextColor(context.colorFromAttr(R.attr.textColorTabSelected))
      viewLists.setTextColor(context.colorFromAttr(R.attr.textColorTab))
    }
  }

  fun selectLists() {
    with(binding) {
      viewShows.setTextColor(context.colorFromAttr(R.attr.textColorTab))
      viewMovies.setTextColor(context.colorFromAttr(R.attr.textColorTab))
      viewLists.setTextColor(context.colorFromAttr(R.attr.textColorTabSelected))
    }
  }

  fun configure(
    mode: TrackingMode,
    withLists: Boolean = false,
  ) {
    with(binding) {
      val first = if (mode.first == MOVIES) viewMovies else viewShows
      if (viewTabs.getChildAt(0) != first) {
        viewTabs.removeView(first)
        viewTabs.addView(first, 0)
      }
      viewShows.visibleIf(SHOWS in mode.tabs)
      viewMovies.visibleIf(MOVIES in mode.tabs)
      viewLists.visibleIf(withLists)
    }
  }

  private fun moveTabs(filterProgress: Float) {
    val direction = if (layoutDirection == LAYOUT_DIRECTION_RTL) 1 else -1
    with(binding.viewTabs) {
      isInvisible = filterProgress == 1F
      alpha = 1F - filterProgress
      translationX = direction * tabsShift * filterProgress
    }
  }

  fun setSyncing(isSyncing: Boolean) {
    with(binding) {
      viewProfileSync.visibleIf(isSyncing)
      val state = if (isSyncing) context.getString(R.string.textMdbListSyncRunning) else null
      ViewCompat.setStateDescription(viewProfile, state)
    }
  }

  override fun setEnabled(enabled: Boolean) {
    with(binding) {
      viewShows.isEnabled = enabled
      viewMovies.isEnabled = enabled
      viewLists.isEnabled = enabled
    }
  }
}
