package com.michaldrabik.ui_progress.calendar.views

import android.content.Context
import android.view.View
import android.widget.TextView
import com.bumptech.glide.Glide
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_progress.calendar.recycler.CalendarListItem
import com.michaldrabik.ui_progress.databinding.ViewCalendarItemBinding
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkClass
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.objenesis.ObjenesisStd

class CalendarItemViewTest {

  private val taps = mutableMapOf<View, View.OnClickListener>()
  private val texts = mutableMapOf<View, CharSequence?>()
  private val binding = ViewCalendarItemBinding::class.java.declaredConstructors.single().run {
    isAccessible = true
    newInstance(*parameterTypes.mapIndexed(::createView).toTypedArray()) as ViewCalendarItemBinding
  }
  private val row = spyk(ObjenesisStd().newInstance(CalendarItemView::class.java)) {
    every { context } returns mockk<Context> { every { getString(any()) } returns "Season %d" }
  }

  @After
  fun tearDown() = unmockkAll()

  @Test
  fun `a revealed premiere stays visible when its real episode replaces the temporary one`() {
    mockkStatic(Glide::class)
    every { Glide.with(any<View>()) } returns mockk(relaxed = true)
    CalendarItemView::class.java
      .getDeclaredField("binding")
      .apply { isAccessible = true }
      .set(row, binding)
    row.revealedSpoilers = RevealedSpoilers()

    bindPremiere(showId = 1, episodeId = -1)
    assertEquals("•••••• •", texts[binding.calendarItemSubtitle2])
    taps.getValue(binding.calendarItemSubtitle2).onClick(binding.calendarItemSubtitle2)

    bindPremiere(showId = 1, episodeId = 10)
    assertEquals("Season 1", texts[binding.calendarItemSubtitle2])

    bindPremiere(showId = 2, episodeId = 20)
    assertEquals("•••••• •", texts[binding.calendarItemSubtitle2])
  }

  private fun bindPremiere(
    showId: Long,
    episodeId: Long,
  ) = row.bind(
    CalendarListItem.Episode(
      show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(showId))),
      image = Image.createUnknown(ImageType.POSTER),
      isLoading = true,
      episode = Episode.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(episodeId)), season = 1, number = 1),
      season = Season.EMPTY,
      isWatched = false,
      isWatchlist = true,
      isSpoilerHidden = true,
      spoilers = SpoilersSettings.INITIAL.copy(isEpisodeTitleHidden = true, isTapToReveal = true),
    ),
  )

  private fun createView(
    index: Int,
    type: Class<*>,
  ) = mockkClass(type.kotlin, relaxed = true).also { view ->
    view as View
    every { view.id } returns index
    every { view.setOnClickListener(any()) } answers { taps[view] = firstArg() }
    if (view is TextView) every { view.setText(any<CharSequence>()) } answers { texts[view] = firstArg() }
  }
}
