package com.michaldrabik.showly2.ui.views

import android.view.ContextThemeWrapper
import android.view.View
import android.view.View.MeasureSpec
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.michaldrabik.showly2.R
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingReminderViewTest {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val movie = RatingPrompt(
    RatingType.MOVIE,
    IdTmdb(1),
    "The Hunger Games: Sunrise on the Reaping",
  )

  @Test
  fun posterAndTitleShareOneActionWhileRateAndDismissActIndependently() {
    instrumentation.runOnMainSync {
      val banner = createBanner()
      val actions = mutableListOf<String>()
      banner.onTitleClick = { actions.add("title") }
      banner.onRateClick = { actions.add("rate") }
      banner.onDismissClick = { actions.add("dismiss") }
      banner.bind(listOf(movie))

      val content = banner.findViewById<View>(R.id.ratingReminderContent)
      assertEquals(View.VISIBLE, content.findViewById<View>(R.id.ratingReminderPoster1).visibility)
      assertEquals(movie.title, content.findViewById<TextView>(R.id.ratingReminderTitle).text.toString())
      content.performClick()
      banner.findViewById<View>(R.id.ratingReminderRate).performClick()
      banner.findViewById<View>(R.id.ratingReminderDismiss).performClick()

      assertEquals(listOf("title", "rate", "dismiss"), actions)
    }
  }

  @Test
  fun longTitlesWrapAtSpacesWithoutAMediaLabel() {
    instrumentation.runOnMainSync {
      val banner = createBanner()
      banner.bind(listOf(movie))
      val width = (396 * banner.resources.displayMetrics.density).toInt()
      banner.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
      banner.layout(0, 0, width, banner.measuredHeight)

      val title = banner.findViewById<TextView>(R.id.ratingReminderTitle)
      assertEquals(2, title.lineCount)
      assertTrue(title.text[title.layout.getLineStart(1) - 1].isWhitespace())
      assertEquals(0, title.layout.getEllipsisCount(1))
      assertEquals(View.GONE, banner.findViewById<View>(R.id.ratingReminderSubtitle).visibility)
    }
  }

  @Test
  fun groupedRemindersCountEachRatingButShowOnePosterPerTitle() {
    instrumentation.runOnMainSync {
      val banner = createBanner()
      val show = RatingPrompt(RatingType.SHOW, IdTmdb(2), "Breaking Bad")
      val episode = RatingPrompt(
        RatingType.EPISODE,
        IdTmdb(3),
        show.title,
        showId = show.id,
        seasonNumber = 5,
        episodeNumber = 16,
        episodeTitle = "Felina",
      )
      val title = banner.findViewById<TextView>(R.id.ratingReminderTitle)
      val subtitle = banner.findViewById<TextView>(R.id.ratingReminderSubtitle)
      val secondPoster = banner.findViewById<View>(R.id.ratingReminderPoster2)
      banner.bind(listOf(movie, episode, show))

      assertEquals(banner.resources.getQuantityString(R.plurals.textRateItems, 3, 3), title.text)
      assertEquals("${movie.title}, ${show.title}", subtitle.text)
      assertEquals(View.VISIBLE, secondPoster.visibility)
      assertEquals(View.GONE, banner.findViewById<View>(R.id.ratingReminderPoster3).visibility)

      banner.bind(listOf(episode))
      assertEquals(show.title, title.text)
      assertEquals("${banner.context.getString(R.string.textSeasonEpisode, 5, 16)} · Felina", subtitle.text)
      assertEquals(View.GONE, secondPoster.visibility)
    }
  }

  private fun createBanner() = RatingReminderView(ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme))
}
