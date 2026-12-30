package com.michaldrabik.repository.images

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_local.sources.ShowImagesLocalDataSource
import com.michaldrabik.data_remote.aws.model.AwsImages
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
import com.michaldrabik.ui_model.Show
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test

class ShowImagesProviderTest : BaseMockTest() {

  @MockK lateinit var localImages: ShowImagesLocalDataSource
  @MockK lateinit var translationsRepository: TranslationsRepository

  private val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)))

  private lateinit var SUT: ShowImagesProvider

  @Before
  override fun setUp() {
    super.setUp()
    every { translationsRepository.getLanguage() } returns "en"
    every { database.showImages } returns localImages
    coEvery { localImages.getByShowId(1, any()) } returns null
    coJustRun { localImages.insertShowImage(any()) }
    coJustRun { localImages.deleteByShowId(1, any()) }
    coEvery { cloud.aws.fetchImagesList() } returns AwsImages(emptyList(), emptyList())
    SUT = ShowImagesProvider(testDispatchers, cloud, database, mappers, translationsRepository)
  }

  @Test
  fun `Should try again after a failed download`() =
    runBlocking {
      val images = TmdbImages.EMPTY.copy(posters = listOf(TmdbImage("poster", 0F, 0, "en")))
      coEvery { cloud.tmdb.fetchShowImages(1) } returnsMany listOf(null, images)

      assertThat(SUT.loadRemoteImage(show, POSTER).status).isEqualTo(UNAVAILABLE)
      assertThat(SUT.findCachedImage(show, POSTER).status).isEqualTo(UNKNOWN)
      coVerify(exactly = 0) { localImages.deleteByShowId(any(), any()) }

      assertThat(SUT.loadRemoteImage(show, POSTER).status).isEqualTo(AVAILABLE)
    }

  @Test
  fun `Should load a poster after a missing wide image`() =
    runBlocking {
      val images = TmdbImages.EMPTY.copy(posters = listOf(TmdbImage("poster", 0F, 0, "en")))
      coEvery { cloud.tmdb.fetchShowImages(1) } returns images
      coEvery { cloud.tmdb.fetchSeasons(1) } returns emptyList()

      assertThat(SUT.loadRemoteImage(show, FANART).status).isEqualTo(UNAVAILABLE)
      assertThat(SUT.loadRemoteImage(show, POSTER).status).isEqualTo(AVAILABLE)
    }

  @Test
  fun `Should not ask again for a show without images`() =
    runBlocking {
      coEvery { cloud.tmdb.fetchShowImages(1) } returns TmdbImages.EMPTY

      repeat(2) { assertThat(SUT.loadRemoteImage(show, POSTER).status).isEqualTo(UNAVAILABLE) }

      coVerify(exactly = 1) { cloud.tmdb.fetchShowImages(1) }
    }
}
