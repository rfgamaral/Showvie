package com.michaldrabik.ui_base.common.views

import android.view.View
import android.widget.TextView
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.michaldrabik.ui_base.databinding.ViewRatingsStripBinding
import com.michaldrabik.ui_model.Ratings
import io.mockk.every
import io.mockk.mockkClass
import io.mockk.spyk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.objenesis.ObjenesisStd

class RatingsStripViewTest {

  private val taps = mutableMapOf<View, View.OnClickListener>()
  private val texts = mutableMapOf<View, CharSequence?>()
  private val binding = ViewRatingsStripBinding::class.java.declaredConstructors.single().run {
    isAccessible = true
    newInstance(*parameterTypes.mapIndexed(::createView).toTypedArray()) as ViewRatingsStripBinding
  }
  private val screen = object : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
  }
  private val strip = spyk(ObjenesisStd().newInstance(RatingsStripView::class.java)) {
    every { getTag(any()) } returns screen
  }

  @Test
  fun `a revealed rating stays visible when the ratings update`() {
    setField("binding", binding)
    setField("colorPrimary\$delegate", lazyOf(0))
    setField("colorSecondary\$delegate", lazyOf(0))
    val ratings = Ratings(
      tmdb = Ratings.Value("8.0", isLoading = false),
      imdb = Ratings.Value("7.5", isLoading = false),
      isHidden = true,
      isTapToReveal = true,
    )
    strip.bind(ratings)
    assertEquals("•.•", texts[binding.viewRatingsStripTmdbValue])

    taps.getValue(binding.viewRatingsStripTmdb).onClick(binding.viewRatingsStripTmdb)
    strip.bind(ratings.copy(score = Ratings.Value("80", isLoading = false)))

    assertEquals("8.0", texts[binding.viewRatingsStripTmdbValue])
    assertEquals("•.•", texts[binding.viewRatingsStripImdbValue])
  }

  private fun setField(
    name: String,
    value: Any,
  ) = RatingsStripView::class.java
    .getDeclaredField(name)
    .apply { isAccessible = true }
    .set(strip, value)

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
