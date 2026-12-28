package com.michaldrabik.showly2.ui.onboarding

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.showly2.ui.onboarding.OnboardingViewModel.Spoiler
import com.michaldrabik.showly2.ui.onboarding.OnboardingViewModel.Step
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_settings.helpers.AppLanguage
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class OnboardingViewModelTest {

  @Test
  fun `restoring setup during MDBList sign-in keeps the current step and earlier choices`() {
    val state = SavedStateHandle()
    val setup = viewModel(state)
    setup.tracking = TrackingMode.MOVIES_FIRST
    setup.toggleRating(RatingType.MOVIE, quick = true)
    setup.setHidden(Spoiler.EPISODE_TITLE, true)
    setup.step = Step.MDBLIST

    val restored = viewModel(SavedStateHandle(state.keys().associateWith { state.get<Any>(it) }))

    assertThat(restored.step).isEqualTo(Step.MDBLIST)
    assertThat(restored.tracking).isEqualTo(TrackingMode.MOVIES_FIRST)
    assertThat(restored.isRated(RatingType.MOVIE, quick = true)).isTrue()
    assertThat(restored.isHidden(Spoiler.EPISODE_TITLE)).isTrue()
  }

  private fun viewModel(state: SavedStateHandle) =
    OnboardingViewModel(
      state = state,
      settings = mockk(),
      ratings = mockk { every { isSelected(RatingType.MOVIE, true) } returns false },
      general = mockk(),
      initials = mockk { every { checkInitialLanguage() } returns AppLanguage.ENGLISH },
    )
}
