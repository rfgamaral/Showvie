package com.michaldrabik.ui_movie.sections.ratings.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common_test.UnconfinedCoroutineDispatchers
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.Ratings
import com.michaldrabik.ui_model.SpoilersSettings
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MovieDetailsRatingSpoilersCaseTest {

  @Test
  fun `hidden ratings can only be revealed with Tap to Reveal on`() =
    runTest {
      assertThat(hideRatings(isTapToReveal = true).isTapToReveal).isTrue()
      assertThat(hideRatings(isTapToReveal = false).isTapToReveal).isFalse()
    }

  private suspend fun hideRatings(isTapToReveal: Boolean): Ratings {
    val ratings = MovieDetailsRatingSpoilersCase(
      dispatchers = UnconfinedCoroutineDispatchers(),
      myMoviesCase = mockk { coEvery { getMyMovie(any()) } returns null },
      watchlistCase = mockk { coEvery { isWatchlist(any()) } returns false },
      hiddenCase = mockk { coEvery { isHidden(any()) } returns false },
      settingsSpoilersRepository = mockk {
        every { getAll() } returns SpoilersSettings.INITIAL.copy(
          isNotCollectedMoviesRatingsHidden = true,
          isTapToReveal = isTapToReveal,
        )
      },
    ).hideSpoilerRatings(Movie.EMPTY, Ratings())

    assertThat(ratings.isHidden).isTrue()
    return ratings
  }
}
