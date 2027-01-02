package com.michaldrabik.ui_search.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_remote.RemoteDataSource
import com.michaldrabik.data_remote.tmdb.TmdbRemoteDataSource
import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.repository.TranslationsRepository
import com.michaldrabik.repository.images.MovieImagesProvider
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_search.BaseMockTest
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.RelaxedMockK
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("EXPERIMENTAL_API_USAGE")
class SearchQueryCaseTest : BaseMockTest() {

  @RelaxedMockK lateinit var cloud: RemoteDataSource
  @RelaxedMockK lateinit var tmdbApi: TmdbRemoteDataSource
  @RelaxedMockK lateinit var mappers: Mappers
  @RelaxedMockK lateinit var settingsRepository: SettingsRepository
  @RelaxedMockK lateinit var showsRepository: ShowsRepository
  @RelaxedMockK lateinit var moviesRepository: MoviesRepository
  @RelaxedMockK lateinit var translationsRepository: TranslationsRepository
  @RelaxedMockK lateinit var showImagesProvider: ShowImagesProvider
  @RelaxedMockK lateinit var movieImagesProvider: MovieImagesProvider

  private lateinit var SUT: SearchQueryCase

  @Before
  override fun setUp() {
    super.setUp()

    coEvery { cloud.tmdb } returns tmdbApi
    coEvery { settingsRepository.isMoviesEnabled } returns true
    coEvery { translationsRepository.getLanguage() } returns "en"

    coEvery { showImagesProvider.findCachedImage(any(), any()) } returns Image.createUnknown(ImageType.POSTER)
    coEvery { movieImagesProvider.findCachedImage(any(), any()) } returns Image.createUnknown(ImageType.POSTER)

    coEvery { showsRepository.myShows.loadAllIds() } returns emptyList()
    coEvery { showsRepository.watchlistShows.loadAllIds() } returns emptyList()
    coEvery { showsRepository.hiddenShows.loadAllIds() } returns emptyList()
    coEvery { moviesRepository.myMovies.loadAllIds() } returns emptyList()
    coEvery { moviesRepository.watchlistMovies.loadAllIds() } returns emptyList()
    coEvery { moviesRepository.hiddenMovies.loadAllIds() } returns emptyList()

    SUT = SearchQueryCase(
      testDispatchers,
      cloud,
      mappers,
      settingsRepository,
      showsRepository,
      moviesRepository,
      translationsRepository,
      showImagesProvider,
      movieImagesProvider,
    )
  }

  @After
  fun tearDown() {
    clearAllMocks()
  }

  @Test
  fun `Should run search query and return results sorted by order`() =
    runTest {
      val item1 = TmdbTitle(id = 1, media_type = "tv", name = "First")
      val item2 = TmdbTitle(id = 1, media_type = "movie", title = "Second")
      val item3 = TmdbTitle(id = 2, media_type = "tv", name = "Third")

      coEvery { tmdbApi.fetchSearch(any(), any()) } returns listOf(item1, item2, item3)

      val result = SUT.searchByQuery("test")

      assertThat(result).hasSize(3)
      assertThat(result[0].order).isEqualTo(1)
      assertThat(result[1].order).isEqualTo(2)
      assertThat(result[2].order).isEqualTo(3)
      coVerify(exactly = 1) { tmdbApi.fetchSearch("test", any()) }
      coVerify(exactly = 2) { showImagesProvider.findCachedImage(any(), any()) }
      coVerify(exactly = 1) { movieImagesProvider.findCachedImage(any(), any()) }
    }

  @Test
  fun `Should mark titles in Hidden`() =
    runTest {
      val show = TmdbTitle(id = 1, media_type = "tv")
      val movie = TmdbTitle(id = 2, media_type = "movie")
      coEvery { tmdbApi.fetchSearch(any(), any()) } returns listOf(show, movie, show.copy(id = 2), movie.copy(id = 1))
      every { mappers.show.fromNetwork(any<TmdbTitle>()) } answers {
        Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(firstArg<TmdbTitle>().id)))
      }
      every { mappers.movie.fromNetwork(any<TmdbTitle>()) } answers {
        Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(firstArg<TmdbTitle>().id)))
      }
      coEvery { showsRepository.hiddenShows.loadAllIds() } returns listOf(1)
      coEvery { moviesRepository.hiddenMovies.loadAllIds() } returns listOf(2)

      val result = SUT.searchByQuery("test")

      assertThat(result.map { it.isHidden }).containsExactly(true, true, false, false).inOrder()
    }
}
