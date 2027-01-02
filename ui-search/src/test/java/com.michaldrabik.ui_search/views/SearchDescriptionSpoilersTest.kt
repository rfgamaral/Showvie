package com.michaldrabik.ui_search.views

import android.view.View
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_base.common.views.ShowView
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_search.R
import com.michaldrabik.ui_search.databinding.ViewShowSearchBinding
import com.michaldrabik.ui_search.databinding.ViewSuggestionSearchBinding
import com.michaldrabik.ui_search.helpers.TestData
import com.michaldrabik.ui_search.recycler.SearchListItem
import io.mockk.every
import io.mockk.mockkClass
import org.junit.Test
import org.objenesis.ObjenesisStd

class SearchDescriptionSpoilersTest {

  private val taps = mutableMapOf<View, View.OnClickListener>()
  private val texts = mutableMapOf<View, CharSequence?>()
  private val suggestion = createBinding<ViewSuggestionSearchBinding>()
  private val result = createBinding<ViewShowSearchBinding>()
  private val spoilers = RevealedSpoilers()

  @Test
  fun `a description revealed in the suggestions stays visible in the results`() {
    every { suggestion.suggestionDescription.id } returns R.id.suggestionDescription
    every { result.showSearchDescription.id } returns R.id.showSearchDescription

    bindDescription<SearchSuggestionView>(suggestion, createItem(tmdbId = 1))
    assertThat(texts[suggestion.suggestionDescription]).isEqualTo("•• •••••")
    taps.getValue(suggestion.suggestionDescription).onClick(suggestion.suggestionDescription)

    bindDescription<SearchItemView>(result, createItem(tmdbId = 1))
    assertThat(texts[result.showSearchDescription]).isEqualTo("He dies.")

    bindDescription<SearchItemView>(result, createItem(tmdbId = 2))
    assertThat(texts[result.showSearchDescription]).isEqualTo("•• •••••")
  }

  @Test
  fun `a title in Hidden follows the Hidden setting`() {
    val hidden = createItem(tmdbId = 1, SpoilersSettings.INITIAL.copy(isHiddenShowsHidden = true)).copy(isHidden = true)
    val visible = hidden.copy(spoilers = SpoilersSettings.INITIAL.copy(isNotCollectedShowsHidden = true))

    bindDescription<SearchSuggestionView>(suggestion, hidden)
    bindDescription<SearchItemView>(result, hidden)
    assertThat(texts.values).containsExactly("•• •••••", "•• •••••")

    bindDescription<SearchSuggestionView>(suggestion, visible)
    bindDescription<SearchItemView>(result, visible)
    assertThat(texts.values).containsExactly("He dies.", "He dies.")
  }

  private fun createItem(
    tmdbId: Long,
    spoilers: SpoilersSettings = SpoilersSettings.INITIAL.copy(isNotCollectedShowsHidden = true, isTapToReveal = true),
  ) = TestData.SEARCH_LIST_ITEM.copy(
    show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(tmdbId)), overview = "He dies."),
    spoilers = spoilers,
  )

  private inline fun <reified T : ShowView<SearchListItem>> bindDescription(
    binding: Any,
    item: SearchListItem,
  ) {
    val row = ObjenesisStd().newInstance(T::class.java)
    row.revealedSpoilers = spoilers
    T::class.java
      .getDeclaredField("view")
      .apply { isAccessible = true }
      .set(row, binding)
    T::class.java
      .getDeclaredMethod("bindDescription", SearchListItem::class.java)
      .apply { isAccessible = true }
      .invoke(row, item)
  }

  private inline fun <reified T> createBinding() =
    T::class.java.declaredConstructors.single().run {
      isAccessible = true
      newInstance(*parameterTypes.map(::createView).toTypedArray()) as T
    }

  private fun createView(type: Class<*>) =
    mockkClass(type.kotlin, relaxed = true).also { view ->
      view as View
      every { view.setOnClickListener(any()) } answers { taps[view] = firstArg() }
      if (view is TextView) every { view.setText(any<CharSequence>()) } answers { texts[view] = firstArg() }
    }
}
