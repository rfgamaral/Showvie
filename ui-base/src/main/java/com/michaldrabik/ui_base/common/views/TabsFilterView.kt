package com.michaldrabik.ui_base.common.views

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Outline
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import androidx.core.view.isInvisible
import androidx.core.widget.doAfterTextChanged
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewTabsFilterBinding
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.hideKeyboard
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.showKeyboard
import com.michaldrabik.ui_base.utilities.extensions.visible

class TabsFilterView : FrameLayout {

  companion object {
    private const val ANIMATION_DURATION = 340L
    private const val DETAILS_START = 0.8F
  }

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewTabsFilterBinding.inflate(LayoutInflater.from(context), this)

  private val closedWidth = resources.getDimensionPixelSize(R.dimen.tabsFilterSize)
  private val iconShift = resources.getDimension(R.dimen.tabsFilterIconShift)
  private val inputShift = resources.getDimension(R.dimen.tabsFilterInputShift)
  private val iconColor = context.colorFromAttr(android.R.attr.textColorPrimary)
  private val iconColorOpen = context.colorFromAttr(R.attr.colorAccent)

  private var animator: ValueAnimator? = null
  private var progress = 0F
  private var isOpen = false

  var onOpenClickListener: (() -> Unit)? = null
  var onCloseClickListener: (() -> Unit)? = null
  var onProgressListener: ((Float) -> Unit)? = null

  init {
    setBackgroundColor(context.colorFromAttr(R.attr.colorCardBackground))
    clipToOutline = true
    outlineProvider = object : ViewOutlineProvider() {
      override fun getOutline(
        view: View,
        outline: Outline,
      ) {
        val hidden = hiddenWidth().toInt()
        val left = if (isRtl()) 0 else hidden
        val right = if (isRtl()) width - hidden else width
        outline.setRoundRect(left, 0, right, height, height / 2F)
      }
    }
    with(binding) {
      viewTabsFilterIcon.onClick {
        if (isOpen) viewTabsFilterInput.showKeyboard() else onOpenClickListener?.invoke()
      }
      viewTabsFilterClose.onClick { onCloseClickListener?.invoke() }
    }
  }

  fun bind(
    @StringRes hint: Int,
    isOpen: Boolean,
    onQueryChanged: (String) -> Unit,
  ) {
    this.isOpen = isOpen
    with(binding) {
      viewTabsFilterIcon.contentDescription = context.getString(hint)
      viewTabsFilterInput.setHint(hint)
      viewTabsFilterInput.doAfterTextChanged { onQueryChanged(it.toString()) }
    }
    render(if (isOpen) 1F else 0F)
    visible()
  }

  fun open() {
    isOpen = true
    animateTo(1F)
    binding.viewTabsFilterInput.showKeyboard()
  }

  fun close() {
    if (!isOpen) return
    isOpen = false
    dismissKeyboard()
    binding.viewTabsFilterInput.setText("")
    animateTo(0F)
  }

  fun dismissKeyboard() {
    with(binding.viewTabsFilterInput) {
      hideKeyboard()
      clearFocus()
    }
  }

  private fun animateTo(target: Float) {
    render(progress)
    animator?.cancel()
    animator = ValueAnimator.ofFloat(progress, target).apply {
      duration = ANIMATION_DURATION
      interpolator = PathInterpolator(0.2F, 0F, 0F, 1F)
      addUpdateListener { render(it.animatedValue as Float) }
      start()
    }
  }

  private fun render(value: Float) {
    progress = value
    val details = ((value - DETAILS_START) / (1F - DETAILS_START)).coerceIn(0F, 1F)
    val direction = if (isRtl()) -1 else 1
    with(binding) {
      viewTabsFilterIcon.translationX = direction * (hiddenWidth() + iconShift * value)
      viewTabsFilterIcon.imageTintList =
        ColorStateList.valueOf(ColorUtils.blendARGB(iconColor, iconColorOpen, value))
      viewTabsFilterInput.isInvisible = !isOpen && value == 0F
      viewTabsFilterInput.alpha = details
      viewTabsFilterInput.translationX = direction * inputShift * (1F - details)
      viewTabsFilterClose.isInvisible = !isOpen && value == 0F
      viewTabsFilterClose.alpha = details
      viewTabsFilterClose.rotation = -90F * (1F - details)
    }
    background.alpha = (255 * value).toInt()
    invalidateOutline()
    onProgressListener?.invoke(value)
  }

  private fun hiddenWidth() = (width - closedWidth) * (1F - progress)

  private fun isRtl() = layoutDirection == LAYOUT_DIRECTION_RTL

  override fun onLayout(
    changed: Boolean,
    left: Int,
    top: Int,
    right: Int,
    bottom: Int,
  ) {
    super.onLayout(changed, left, top, right, bottom)
    render(progress)
  }

  override fun onTouchEvent(event: MotionEvent) = isOpen || super.onTouchEvent(event)

  override fun onDetachedFromWindow() {
    animator?.cancel()
    super.onDetachedFromWindow()
  }
}
