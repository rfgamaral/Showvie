package com.michaldrabik.ui_search.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_search.BaseMockTest
import com.michaldrabik.ui_search.helpers.TestData
import io.mockk.coEvery
import io.mockk.impl.annotations.RelaxedMockK
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SearchInvalidateItemCaseTest : BaseMockTest() {

  @RelaxedMockK lateinit var showsRepository: ShowsRepository
  @RelaxedMockK lateinit var moviesRepository: MoviesRepository

  @Test
  fun `Should notice a title moved to Hidden`() =
    runTest {
      val case = SearchInvalidateItemCase(testDispatchers, showsRepository, moviesRepository)
      val show = TestData.SEARCH_LIST_ITEM.copy(show = Show.EMPTY.copy(title = "Show"))
      val movie = TestData.SEARCH_LIST_ITEM.copy(movie = Movie.EMPTY.copy(title = "Movie"))
      coEvery { showsRepository.hiddenShows.exists(any()) } returns true
      coEvery { moviesRepository.hiddenMovies.exists(any()) } returns true

      assertThat(case.checkFollowedState(show)).isEqualTo(Triple(false, false, true))
      assertThat(case.checkFollowedState(movie)).isEqualTo(Triple(false, false, true))
    }
}
