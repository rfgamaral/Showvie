package com.michaldrabik.showly2.ui.views

import android.content.res.Configuration
import android.graphics.Outline
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import androidx.test.platform.app.InstrumentationRegistry
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.showly2.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomMenuViewTest {

  private val instrumentation = InstrumentationRegistry.getInstrumentation()

  @Test
  fun selectionKeepsAllLabelsOneIconAndAStableWidth() {
    instrumentation.runOnMainSync {
      val menu = createMenu(Configuration.UI_MODE_NIGHT_NO)
      val tabs = with(menu.binding) { listOf(menuProgress, menuDiscover, menuCollection) }
      val widths = tabs.map { selected ->
        menu.selectedItemId = selected.id
        menu.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)

        assertTrue(tabs.all { it.text.isNotBlank() })
        assertEquals(selected, tabs.single { it.isSelected })
        assertEquals(selected, tabs.single { it.icon != null })
        menu.measuredWidth
      }
      assertEquals(1, widths.distinct().size)
    }
  }

  @Test
  fun modeSwitcherUsesTabSizingAndShowsBothIconsInEitherOrder() {
    instrumentation.runOnMainSync {
      val menu = createMenu(Configuration.UI_MODE_NIGHT_YES)
      val modes = with(menu.binding) { listOf(bottomMenuFirstMode, bottomMenuSecondMode) }
      val labels = listOf(R.string.textShows, R.string.textMovies).map { menu.context.getString(it) }
      for (order in listOf(TrackingMode.SHOWS_FIRST, TrackingMode.MOVIES_FIRST)) {
        menu.trackingMode = order
        val expected = if (order == TrackingMode.SHOWS_FIRST) labels else labels.reversed()
        assertEquals(expected, modes.map { it.text.toString() })
        for (mode in modes) {
          assertTrue(mode.icon != null)
          assertEquals(menu.binding.menuProgress.iconSize, mode.iconSize)
          assertEquals(menu.binding.menuProgress.textSize, mode.textSize, 0F)
        }
      }
    }
  }

  @Test
  fun lightThemeHalvesTheToolbarShadowOpacity() {
    instrumentation.runOnMainSync {
      fun shadowAlpha(mode: Int): Float {
        val menu = createMenu(mode)
        menu.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        menu.background.setBounds(0, 0, menu.measuredWidth, menu.measuredHeight)
        val outline = Outline()
        menu.outlineProvider.getOutline(menu, outline)
        return outline.alpha
      }

      assertEquals(1F, shadowAlpha(Configuration.UI_MODE_NIGHT_YES), 0F)
      assertEquals(0.5F, shadowAlpha(Configuration.UI_MODE_NIGHT_NO), 0F)
    }
  }

  private fun createMenu(mode: Int): BottomMenuView {
    val config = Configuration().apply { uiMode = mode }
    val context = instrumentation.targetContext.createConfigurationContext(config)
    return BottomMenuView(ContextThemeWrapper(context, R.style.AppTheme)).apply {
      setBackgroundResource(R.drawable.bg_bottom_menu)
    }
  }
}
