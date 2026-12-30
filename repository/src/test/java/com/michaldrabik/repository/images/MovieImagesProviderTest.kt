package com.michaldrabik.repository.images

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_local.sources.MovieImagesLocalDataSource
import com.michaldrabik.data_remote.tmdb.model.TmdbImage
import com.michaldrabik.data_remote.tmdb.model.TmdbImages
import com.michaldrabik.repository.TranslationsRepository
import com.michaldrabik.repository.common.BaseMockTest
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.ImageStatus.AVAILABLE
import com.michaldrabik.ui_model.ImageStatus.UNAVAILABLE
import com.michaldrabik.ui_model.ImageStatus.UNKNOWN
import com.michaldrabik.ui_model.ImageType.FANART
import com.michaldrabik.ui_model.ImageType.POSTER
import com.michaldrabik.ui_model.Movie
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test

class MovieImagesProviderTest : BaseMockTest() {

  @MockK lateinit var localImages: MovieImagesLocalDataSource
  @MockK lateinit var translationsRepository: TranslationsRepository

  private val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)))

  private lateinit var SUT: MovieImagesProvider

  @Before
  override fun setUp() {
    super.setUp()
    every { translationsRepository.getLanguage() } returns "en"
    every { database.movieImages } returns localImages
    coEvery { localImages.getByMovieId(1, any()) } returns null
    coJustRun { localImages.insertMovieImage(any()) }
    coJustRun { localImages.deleteByMovieId(1, any()) }
    SUT = MovieImagesProvider(testDispatchers, cloud, database, mappers, translationsRepository)
  }

  @Test
  fun `Should try again after a failed download`() =
    runBlocking {
      val images = TmdbImages.EMPTY.copy(posters = listOf(TmdbImage("poster", 0F, 0, "en")))
      coEvery { cloud.tmdb.fetchMovieImages(1) } returnsMany listOf(null, images)

      assertThat(SUT.loadRemoteImage(movie, POSTER).status).isEqualTo(UNAVAILABLE)
      assertThat(SUT.findCachedImage(movie, POSTER).status).isEqualTo(UNKNOWN)
      coVerify(exactly = 0) { localImages.deleteByMovieId(any(), any()) }

      assertThat(SUT.loadRemoteImage(movie, POSTER).status).isEqualTo(AVAILABLE)
    }

  @Test
  fun `Should load a poster after a missing wide image`() =
    runBlocking {
      val images = TmdbImages.EMPTY.copy(posters = listOf(TmdbImage("poster", 0F, 0, "en")))
      coEvery { cloud.tmdb.fetchMovieImages(1) } returns images

      assertThat(SUT.loadRemoteImage(movie, FANART).status).isEqualTo(UNAVAILABLE)
      assertThat(SUT.loadRemoteImage(movie, POSTER).status).isEqualTo(AVAILABLE)
    }

  @Test
  fun `Should not ask again for a movie without images`() =
    runBlocking {
      coEvery { cloud.tmdb.fetchMovieImages(1) } returns TmdbImages.EMPTY

      repeat(2) { assertThat(SUT.loadRemoteImage(movie, POSTER).status).isEqualTo(UNAVAILABLE) }

      coVerify(exactly = 1) { cloud.tmdb.fetchMovieImages(1) }
    }
}
