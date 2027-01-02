package com.michaldrabik.ui_progress_movies.progress.views

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_base.utilities.extensions.colorStateListFromAttr
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_progress_movies.databinding.ViewProgressMoviesMainItemBinding
import com.michaldrabik.ui_progress_movies.progress.recycler.ProgressMovieListItem
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkClass
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.objenesis.ObjenesisStd

class ProgressMoviesItemViewTest {

  private val clickable = mutableMapOf<View, Boolean>()
  private val texts = mutableMapOf<View, CharSequence?>()
  private val binding = ViewProgressMoviesMainItemBinding::class.java.declaredConstructors.single().run {
    isAccessible = true
    newInstance(*parameterTypes.mapIndexed(::createView).toTypedArray()) as ViewProgressMoviesMainItemBinding
  }
  private val row = spyk(ObjenesisStd().newInstance(ProgressMoviesItemView::class.java)) {
    every { context } returns mockk<Context>()
  }

  @After
  fun tearDown() = unmockkAll()

  @Before
  fun setUp() {
    mockkStatic("com.michaldrabik.ui_base.utilities.extensions.ContextExtensionsKt")
    mockkConstructor(TypedValue::class)
    every { any<Context>().colorStateListFromAttr(any(), any(), any()) } returns mockk()
    setField("binding", binding)
    row.revealedSpoilers = RevealedSpoilers()
  }

  @Test
  fun `ratings follow the Watchlist movies setting`() {
    bindRating(SortOrder.RATING, SpoilersSettings.INITIAL.copy(isMyShowsRatingsHidden = true))
    assertEquals("7.5", texts[binding.progressMovieItemRating])

    bindRating(SortOrder.RATING, SpoilersSettings.INITIAL.copy(isWatchlistMoviesRatingsHidden = true))
    assertEquals("•.•", texts[binding.progressMovieItemRating])
  }

  @Test
  fun `your own rating can't be tapped after the hidden rating it replaced`() {
    val spoilers = SpoilersSettings.INITIAL.copy(isWatchlistMoviesRatingsHidden = true, isTapToReveal = true)

    bindRating(SortOrder.RATING, spoilers)
    assertEquals("•.•", texts[binding.progressMovieItemRating])
    assertEquals(true, clickable[binding.progressMovieItemRating])

    bindRating(SortOrder.USER_RATING, spoilers)
    assertFalse(clickable.getValue(binding.progressMovieItemRating))
  }

  private fun bindRating(
    sortOrder: SortOrder,
    spoilers: SpoilersSettings,
  ) {
    val item = ProgressMovieListItem.MovieItem(
      movie = Movie.EMPTY.copy(rating = 7.5F),
      image = Image.createUnknown(ImageType.POSTER),
      isPinned = false,
      sortOrder = sortOrder,
      userRating = 9f,
      spoilers = spoilers,
    )
    setField("item", item)
    ProgressMoviesItemView::class.java
      .getDeclaredMethod("bindRating", item::class.java)
      .apply { isAccessible = true }
      .invoke(row, item)
  }

  private fun setField(
    name: String,
    value: Any,
  ) = ProgressMoviesItemView::class.java
    .getDeclaredField(name)
    .apply { isAccessible = true }
    .set(row, value)

  private fun createView(
    index: Int,
    type: Class<*>,
  ) = mockkClass(type.kotlin, relaxed = true).also { view ->
    view as View
    every { view.id } returns index
    every { view.setOnClickListener(any()) } answers { clickable[view] = true }
    every { view.setClickable(any()) } answers { clickable[view] = firstArg() }
    if (view is TextView) every { view.setText(any<CharSequence>()) } answers { texts[view] = firstArg() }
  }
}
