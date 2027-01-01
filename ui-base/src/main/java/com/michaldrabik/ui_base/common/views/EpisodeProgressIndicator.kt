package com.michaldrabik.ui_base.common.views

import android.content.Context
import android.util.AttributeSet
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlin.math.roundToInt

class EpisodeProgressIndicator(
  context: Context,
  attrs: AttributeSet?,
) : LinearProgressIndicator(context, attrs) {

  override fun setProgressCompat(
    progress: Int,
    animated: Boolean,
  ) {
    super.setProgressCompat(progress, animated)
    updateIndicator()
  }

  override fun onSizeChanged(
    w: Int,
    h: Int,
    oldw: Int,
    oldh: Int,
  ) {
    super.onSizeChanged(w, h, oldw, oldh)
    updateIndicator()
  }

  private fun updateIndicator() {
    if (width <= 0) return
    val filled = episodeProgressWidth(progress, max, width, trackThickness, indicatorTrackGapSize)
    progressDrawable?.apply {
      val target = filled?.let { (10_000 * it / width).roundToInt() } ?: level
      val animationStart = if (target == 0) 1 else target - 1
      level = animationStart
      jumpToCurrentState()
      level = target
      jumpToCurrentState()
    }
  }
}

internal fun episodeProgressWidth(
  watched: Int,
  total: Int,
  width: Int,
  thickness: Int,
  gap: Int,
): Float? {
  if (watched <= 0 || watched >= total) return null
  val available = width - gap - 2 * thickness
  if (available <= 0) return null

  return thickness + available * (watched.toFloat() / total)
}
