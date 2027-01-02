package com.michaldrabik.ui_episodes.details

import android.graphics.drawable.Drawable
import android.view.View
import android.widget.TextView
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_base.utilities.FragmentViewBindingDelegate
import com.michaldrabik.ui_episodes.databinding.ViewEpisodeDetailsBinding
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.SpoilersSettings
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkClass
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class EpisodeDetailsBottomSheetTest {

  @get:Rule
  val instantTaskExecutorRule = InstantTaskExecutorRule()

  private val taps = mutableMapOf<View, View.OnClickListener>()
  private val texts = mutableMapOf<View, CharSequence>()
  private val visibilities = mutableMapOf<View, Int>()
  private val binding = ViewEpisodeDetailsBinding::class.java.declaredConstructors.single().run {
    isAccessible = true
    newInstance(*parameterTypes.mapIndexed(::createView).toTypedArray()) as ViewEpisodeDetailsBinding
  }
  private val sheet by lazy { EpisodeDetailsBottomSheet() }

  @Before
  fun setUp() {
    val request = mockk<RequestBuilder<Drawable>>(relaxed = true) {
      every { transform(*anyVararg()) } returns this@mockk
      every { transition(any()) } returns this@mockk
      every { addListener(any()) } returns this@mockk
    }
    mockkStatic(Glide::class)
    every { Glide.with(any<Fragment>()) } returns mockk { every { load(any<String>()) } returns request }

    val episode = Episode.EMPTY.copy(title = "The End", overview = "He dies.")
    val options = EpisodeDetailsBottomSheet::class.java.declaredClasses
      .single { it.simpleName == "Options" }
      .declaredConstructors
      .single { it.parameterCount == 5 }
      .apply { isAccessible = true }
      .newInstance(Ids.EMPTY, episode, null, false, false)
    setDelegate("options", lazyOf(options))
    setDelegate("revealedSpoilers", lazyOf(RevealedSpoilers()))
    setDelegate("cornerRadius", lazyOf(0F))
    setDelegate(
      "binding",
      mockk<FragmentViewBindingDelegate<ViewEpisodeDetailsBinding>> {
        every { getValue(any(), any()) } returns binding
      },
    )
    texts[binding.episodeDetailsRating] = "8.0 (10 votes)"
  }

  @After
  fun tearDown() = unmockkAll()

  @Test
  fun `each revealed detail stays visible when the sheet updates, and the others stay hidden`() {
    val shown = mutableListOf("••• •••", "•• •••••", "•.• (•••••)", "hidden image")
    render()
    assertThat(details()).isEqualTo(shown)

    with(binding) {
      listOf(
        episodeDetailsTitle to "The End",
        episodeDetailsOverview to "He dies.",
        episodeDetailsRating to "8.0 (10 votes)",
        episodeDetailsImagePlaceholder to "visible image",
      )
    }.forEachIndexed { index, (view, revealed) ->
      taps.getValue(view).onClick(view)
      render()

      shown[index] = revealed
      assertThat(details()).isEqualTo(shown)
    }
  }

  private fun render() {
    val state = EpisodeDetailsUiState(
      image = Image.createUnknown(ImageType.FANART),
      spoilers = SpoilersSettings.INITIAL.copy(
        isEpisodeTitleHidden = true,
        isEpisodeDescriptionHidden = true,
        isEpisodeRatingHidden = true,
        isEpisodeImageHidden = true,
        isTapToReveal = true,
      ),
    )
    EpisodeDetailsBottomSheet::class.java
      .getDeclaredMethod("render", EpisodeDetailsUiState::class.java)
      .apply { isAccessible = true }
      .invoke(sheet, state)
  }

  private fun details() =
    with(binding) {
      listOf(
        texts[episodeDetailsTitle].toString(),
        texts[episodeDetailsOverview].toString(),
        texts[episodeDetailsRating].toString(),
        if (visibilities[episodeDetailsImage] == View.VISIBLE) "visible image" else "hidden image",
      )
    }

  private fun setDelegate(
    name: String,
    delegate: Any,
  ) = EpisodeDetailsBottomSheet::class.java
    .getDeclaredField("$name\$delegate")
    .apply { isAccessible = true }
    .set(sheet, delegate)

  private fun createView(
    index: Int,
    type: Class<*>,
  ) = mockkClass(type.kotlin, relaxed = true).also { view ->
    view as View
    every { view.id } returns index
    every { view.visibility } answers { visibilities[view] ?: View.VISIBLE }
    every { view.visibility = any() } answers { visibilities[view] = firstArg() }
    every { view.setOnClickListener(any()) } answers { taps[view] = firstArg() }
    if (view is TextView) {
      every { view.text } answers { texts[view] ?: "" }
      every { view.setText(any<CharSequence>()) } answers { texts[view] = firstArg() }
    }
  }
}
