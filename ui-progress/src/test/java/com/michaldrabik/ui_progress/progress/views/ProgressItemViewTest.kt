package com.michaldrabik.ui_progress.progress.views

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_base.utilities.extensions.colorStateListFromAttr
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_progress.databinding.ViewProgressItemBinding
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem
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
import org.junit.Test
import org.objenesis.ObjenesisStd

class ProgressItemViewTest {

  private val clickable = mutableMapOf<View, Boolean>()
  private val texts = mutableMapOf<View, CharSequence?>()
  private val binding = ViewProgressItemBinding::class.java.declaredConstructors.single().run {
    isAccessible = true
    newInstance(*parameterTypes.mapIndexed(::createView).toTypedArray()) as ViewProgressItemBinding
  }
  private val row = spyk(ObjenesisStd().newInstance(ProgressItemView::class.java)) {
    every { context } returns mockk<Context>()
  }

  @After
  fun tearDown() = unmockkAll()

  @Test
  fun `your own rating can't be tapped after the hidden rating it replaced`() {
    mockkStatic("com.michaldrabik.ui_base.utilities.extensions.ContextExtensionsKt")
    mockkConstructor(TypedValue::class)
    every { any<Context>().colorStateListFromAttr(any(), any(), any()) } returns mockk()
    setField("binding", binding)
    row.revealedSpoilers = RevealedSpoilers()

    bindRating(SortOrder.RATING)
    assertEquals("•.•", texts[binding.progressItemRating])
    assertEquals(true, clickable[binding.progressItemRating])

    bindRating(SortOrder.USER_RATING)
    assertFalse(clickable.getValue(binding.progressItemRating))
  }

  private fun bindRating(sortOrder: SortOrder) {
    val item = ProgressListItem.Episode(
      show = Show.EMPTY,
      image = Image.createUnknown(ImageType.POSTER),
      episode = null,
      season = null,
      totalCount = 0,
      watchedCount = 0,
      isWatched = false,
      isUpcoming = false,
      isPinned = false,
      isOnHold = false,
      isDropped = false,
      isLater = false,
      sortOrder = sortOrder,
      userRating = 9f,
      spoilers = mockk<SpoilersSettings> {
        every { isMyShowsRatingsHidden } returns true
        every { isTapToReveal } returns true
      },
    )
    setField("item", item)
    ProgressItemView::class.java
      .getDeclaredMethod("bindRating", item::class.java)
      .apply { isAccessible = true }
      .invoke(row, item)
  }

  private fun setField(
    name: String,
    value: Any,
  ) = ProgressItemView::class.java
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
