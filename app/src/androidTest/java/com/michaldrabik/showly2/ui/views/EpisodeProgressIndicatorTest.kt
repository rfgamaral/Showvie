package com.michaldrabik.showly2.ui.views

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Choreographer
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.michaldrabik.showly2.R
import com.michaldrabik.ui_base.common.views.EpisodeProgressIndicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit.SECONDS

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

  @Test
  fun fullBarStaysFullOnTheNextFrame() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val expectedColor = CompletableFuture<Int>()
    val drawnColor = CompletableFuture<Int>()
    instrumentation.runOnMainSync {
      val context = ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme)
      val row = LayoutInflater.from(context).inflate(R.layout.view_progress_item, FrameLayout(context))
      val progress = row.findViewById<EpisodeProgressIndicator>(R.id.progressItemProgress)
      progress.max = 24
      progress.setProgressCompat(24, false)
      progress.layout(0, 0, 300, progress.trackThickness)
      expectedColor.complete(progress.indicatorColor.first())

      Choreographer.getInstance().postFrameCallback {
        val bitmap = Bitmap.createBitmap(progress.width, progress.height, Bitmap.Config.ARGB_8888)
        requireNotNull(progress.progressDrawable).apply {
          setVisible(true, false)
          draw(Canvas(bitmap))
        }
        drawnColor.complete(bitmap.getPixel(progress.width * 3 / 4, progress.height / 2))
      }
    }

    assertEquals(expectedColor.get(5, SECONDS), drawnColor.get(5, SECONDS))
  }
}
