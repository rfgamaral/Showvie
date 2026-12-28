package com.michaldrabik.ui_progress.helpers

import com.michaldrabik.repository.TranslationsRepository
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.Translation
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressTranslationsTest {

  private val repository = mockk<TranslationsRepository>()
  private val translations = ProgressTranslations(repository)
  private val show = Show.EMPTY
  private val episode = Episode.EMPTY
  private val current = TranslationsBundle(show = Translation("A série", "", "pt-PT"))
  private val title = Translation("O comboio", "", "pt-PT")

  @Test
  fun `a cached show title still allows a missing episode title to load`() =
    runTest {
      every { repository.getLanguage() } returns "pt-PT"
      coEvery { repository.loadTranslation(episode, show.ids.tmdb, "pt-PT") } returns title

      assertEquals(current.copy(episode = title), translations.load(show, episode, current))
    }

  @Test
  fun `a language change discards an episode translation still loading`() =
    runTest {
      every { repository.getLanguage() } returns "pt-PT" andThen "pt-BR"
      coEvery { repository.loadTranslation(episode, show.ids.tmdb, "pt-PT") } returns title

      assertNull(translations.load(show, episode, current))
    }
}
