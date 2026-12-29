package com.michaldrabik.showly2.ui.views

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.michaldrabik.showly2.R
import com.michaldrabik.ui_base.common.views.EpisodeProgressIndicator
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeProgressIndicatorTest {
  @Test
  fun progressRowCanBindEpisodeCountsBeforeItsFirstLayout() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.runOnMainSync {
      val context = ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme)
      val row = LayoutInflater.from(context).inflate(R.layout.view_progress_item, FrameLayout(context))
      val progress = row.findViewById<EpisodeProgressIndicator>(R.id.progressItemProgress)
      progress.max = 1000
      progress.setProgressCompat(999, false)
      progress.layout(0, 0, 300, progress.trackThickness)

      val unadjusted = 10_000 * progress.progress / progress.max
      assertTrue(requireNotNull(progress.progressDrawable).level in 1 until unadjusted)
    }
  }
}
