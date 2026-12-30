package com.michaldrabik.showly2.ui.views

import android.content.Context
import android.content.res.Configuration
import android.graphics.Outline
import android.transition.Fade
import android.transition.TransitionManager
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.MotionEvent.ACTION_CANCEL
import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_MOVE
import android.view.MotionEvent.ACTION_UP
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.michaldrabik.common.Mode
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.ViewBottomMenuBinding
import kotlin.math.abs

class BottomMenuView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  val binding = ViewBottomMenuBinding.inflate(LayoutInflater.from(context), this)
  private val itemIcons = with(binding) {
    listOf(menuProgress, menuDiscover, menuCollection).associateWith { it.icon }
  }
  private val minTabWidth = binding.menuProgress.minWidth
  private val swipeThreshold = 40 * resources.displayMetrics.density
  private var touchX = 0F
  private val modeActions = mutableListOf<Int>()

  var onItemSelected: ((Int) -> Unit)? = null
  var onModeSelected: ((Mode) -> Unit)? = null

  var trackingMode = TrackingMode.SHOWS_FIRST
    set(value) {
      field = value
      binding.bottomMenuFirstMode.bindMode(value.first)
      binding.bottomMenuSecondMode.bindMode(value.tabs.last())
      updateModeActions()
    }

  var selectedItemId = NO_ID
    set(value) {
      if (field == value) return
      val previousId = field
      field = value
      itemIcons.forEach { (item, icon) ->
        item.isSelected = item.id == value
        item.icon = if (item.isSelected) icon else null
        item.minWidth = minTabWidth + if (item.isSelected) item.iconSize + item.iconPadding else 0
      }
      updateModeActions(previousId)
    }

  init {
    softenLightShadow()
    selectedItemId = R.id.menuProgress
    itemIcons.keys.forEach { item -> item.setOnClickListener { onItemSelected?.invoke(item.id) } }
  }

  override fun setEnabled(enabled: Boolean) {
    super.setEnabled(enabled)
    itemIcons.keys.forEach { it.isEnabled = enabled }
  }

  override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
    if (!trackingMode.both || !isEnabled) return false
    when (ev.actionMasked) {
      ACTION_DOWN -> touchX = ev.x
      ACTION_MOVE -> if (abs(ev.x - touchX) > swipeThreshold) {
        showModes(true)
        highlightMode(ev.x)
        return true
      }
    }
    return false
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (!binding.bottomMenuModeLayout.isVisible) return super.onTouchEvent(event)
    when (event.actionMasked) {
      ACTION_MOVE -> highlightMode(event.x)
      ACTION_UP -> {
        highlightMode(event.x)
        performClick()
        showModes(false)
      }
      ACTION_CANCEL -> showModes(false)
    }
    return true
  }

  override fun performClick(): Boolean {
    val handled = super.performClick()
    if (!binding.bottomMenuModeLayout.isVisible) return handled
    return selectMode(if (binding.bottomMenuFirstMode.isSelected) trackingMode.first else trackingMode.tabs.last())
  }

  private fun MaterialButton.bindMode(mode: Mode) {
    val shows = mode == Mode.SHOWS
    setText(if (shows) R.string.textShows else R.string.textMovies)
    setIconResource(if (shows) R.drawable.onboarding_show else R.drawable.onboarding_movie)
  }

  private fun updateModeActions(previousId: Int = selectedItemId) {
    itemIcons.keys.firstOrNull { it.id == previousId }?.let { previous ->
      modeActions.forEach { ViewCompat.removeAccessibilityAction(previous, it) }
    }
    modeActions.clear()
    if (!trackingMode.both) return
    val item = itemIcons.keys.firstOrNull { it.id == selectedItemId } ?: return
    for (mode in trackingMode.tabs) {
      val label = if (mode == Mode.SHOWS) R.string.textShows else R.string.textMovies
      modeActions += ViewCompat.addAccessibilityAction(item, context.getString(label)) { _, _ -> selectMode(mode) }
    }
  }

  private fun selectMode(mode: Mode): Boolean {
    if (!isEnabled || !trackingMode.both) return false
    onModeSelected?.invoke(mode)
    return true
  }

  private fun isFirstMode(x: Float) = (x < width / 2F) != (layoutDirection == LAYOUT_DIRECTION_RTL)

  private fun highlightMode(x: Float) {
    binding.bottomMenuFirstMode.isSelected = isFirstMode(x)
    binding.bottomMenuSecondMode.isSelected = !binding.bottomMenuFirstMode.isSelected
  }

  private fun showModes(show: Boolean) {
    TransitionManager.beginDelayedTransition(this, Fade().setDuration(150L))
    binding.bottomNavigationView.isInvisible = show
    binding.bottomMenuModeLayout.isVisible = show
  }
}

internal fun View.softenLightShadow() {
  val mode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
  if (mode != Configuration.UI_MODE_NIGHT_NO) return
  outlineProvider = object : ViewOutlineProvider() {
    override fun getOutline(
      view: View,
      outline: Outline,
    ) {
      BACKGROUND.getOutline(view, outline)
      outline.alpha *= 0.5F
    }
  }
}
