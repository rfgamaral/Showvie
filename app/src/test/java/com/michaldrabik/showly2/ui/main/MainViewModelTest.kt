package com.michaldrabik.showly2.ui.main

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsListItem
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
  private val prompts = mockk<RatingPromptsRepository>()

  @Before
  fun setUp() {
    Dispatchers.setMain(Dispatchers.Unconfined)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `the banner shows a cached title while its poster is still loading`() {
    val movie = RatingPrompt(RatingType.MOVIE, IdTmdb(42), "Movie")
    val withPoster = movie.copy(posterUrl = "/poster.jpg")
    val loaded = CompletableDeferred<List<RatingPrompt>>()
    coEvery { prompts.loadReminders(any()) } coAnswers {
      firstArg<(List<RatingPrompt>) -> Unit>()(listOf(movie))
      loaded.await()
    }
    val model = viewModel(SavedStateHandle())

    model.loadRatingReminders()
    assertThat(model.ratingReminders.value).containsExactly(movie)

    loaded.complete(listOf(withPoster))
    assertThat(model.ratingReminders.value).containsExactly(withPoster)
  }

  @Test
  fun `returning from a title after process recreation keeps only unfinished rating drafts`() {
    val state = SavedStateHandle()
    val original = viewModel(state)
    val movie = RatingPrompt(RatingType.MOVIE, IdTmdb(42), "Movie")
    val show = RatingPrompt(RatingType.SHOW, IdTmdb(42), "Show")
    val draft = RatingsListItem(show, 7.5F, "The ending", spoiler = true, expanded = true)
    original.pendingRatings = arrayListOf(RatingsListItem(movie), draft)
    original.forgetRatings(listOf(movie))

    val restored = viewModel(SavedStateHandle(state.keys().associateWith { state.get<Any>(it) }))

    assertThat(restored.pendingRatings).containsExactly(draft)
  }

  private fun viewModel(state: SavedStateHandle) =
    MainViewModel(
      initCase = mockk(),
      tipsCase = mockk(),
      account = mockk(),
      mdbListCase = mockk(),
      backupCase = mockk(),
      clearingCase = mockk(),
      announcementsCase = mockk(),
      linksCase = mockk(),
      settingsRepository = mockk { every { trackingMode } returns TrackingMode.SHOWS_FIRST },
      generalSettings = mockk(),
      ratingPrompts = prompts,
      savedStateHandle = state,
    )
}
