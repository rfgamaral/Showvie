package com.michaldrabik.repository

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.Movie
import com.michaldrabik.data_local.database.model.Season
import com.michaldrabik.data_local.database.model.Show
import com.michaldrabik.repository.images.MovieImagesProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.settings.SettingsRatingsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageStatus
import com.michaldrabik.ui_model.ImageType.POSTER
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.RatingType.EPISODE
import com.michaldrabik.ui_model.RatingType.MOVIE
import com.michaldrabik.ui_model.RatingType.SEASON
import com.michaldrabik.ui_model.RatingType.SHOW
import com.michaldrabik.ui_model.ShowStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime

class RatingPromptsRepositoryTest {
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val ratingsSettings = mockk<SettingsRatingsRepository>()
  private val settings = mockk<SettingsRepository>()
  private val mappers = mockk<Mappers>()
  private val movieImages = mockk<MovieImagesProvider>(relaxed = true)
  private val repository = RatingPromptsRepository(
    local,
    ratingsSettings,
    settings,
    mockk(relaxed = true),
    mockk(relaxed = true),
    movieImages,
    mappers,
  )

  private val log = mutableMapOf<String, Map<Long, Long>>()
  private val show = mockk<Show>(relaxed = true)
  private val now = nowUtc()
  private val everything = RatingType.entries.toSet()

  init {
    val saved = local.mdbListSyncLog
    coEvery { saved.get(any()) } answers {
      log[firstArg()].orEmpty().map { (id, version) -> MdbListSyncLog(firstArg(), id, version) }
    }
    coEvery { saved.forget(any(), any()) } answers {
      log[firstArg()] = log[firstArg()].orEmpty() - secondArg<List<Long>>().toSet()
    }
    coEvery { saved.record(any()) } answers {
      firstArg<List<MdbListSyncLog>>().forEach {
        log[it.bucket] = log[it.bucket].orEmpty() + (it.id to it.version)
      }
    }
    every { settings.isMoviesEnabled } returns true
    every { ratingsSettings.quickRatings } returns everything
    every { ratingsSettings.reminders } returns everything
    every { mappers.show } returns mockk(relaxed = true)
    every { mappers.movie } returns mockk(relaxed = true)
    every { mappers.episode } returns mockk(relaxed = true)
    coEvery { local.ratings.getAllByType(any(), any()) } returns emptyList()
    every { show.status } returns ShowStatus.ENDED.key
    coEvery { local.shows.getById(SHOW_ID) } returns show
    saveMovie(now)
  }

  @Test
  fun `an episode in the middle of a season only asks about the episode`() =
    runBlocking {
      saveShow(episode(11, 1, now), episode(12, 1, null))

      assertEquals(listOf(EPISODE to 11L), quick(EPISODE, 11))
    }

  @Test
  fun `a returning show only offers its season and episode even with a queued show reminder`() =
    runBlocking {
      saveShow(episode(11, 1, now))
      repository.addReminders(EPISODE, mapOf(11L to now.toMillis()))
      every { show.status } returns ShowStatus.RETURNING.key

      val expected = listOf(SEASON to 1L, EPISODE to 11L)
      assertEquals(expected, quick(EPISODE, 11))
      assertEquals(expected, reminders())
    }

  @Test
  fun `a completed canceled show qualifies even with an unwatched special`() =
    runBlocking {
      saveShow(episode(1, 0, null), episode(11, 1, now))
      every { show.status } returns ShowStatus.CANCELED.key

      assertEquals(listOf(SHOW to SHOW_ID, SEASON to 1L, EPISODE to 11L), quick(EPISODE, 11))
    }

  @Test
  fun `an ended show with missing aired episodes does not qualify`() =
    runBlocking {
      saveShow(episode(11, 1, now))
      every { show.airedEpisodes } returns 2

      assertEquals(listOf(SEASON to 1L, EPISODE to 11L), quick(EPISODE, 11))
    }

  @Test
  fun `an unwatched future season prevents a show rating`() =
    runBlocking {
      saveShow(episode(11, 1, now.minusDays(30)), episode(21, 2, now), episode(31, 3, null, now.plusDays(9)))

      assertEquals(listOf(SEASON to 2L, EPISODE to 21L), quick(EPISODE, 21))
    }

  @Test
  fun `a finished season asks about the show only when every other season is watched`() =
    runBlocking {
      saveShow(episode(11, 1, null), episode(21, 2, now))

      assertEquals(listOf(SEASON to 2L, EPISODE to 21L), quick(EPISODE, 21))
    }

  @Test
  fun `an earlier season without air dates still has to be watched`() =
    runBlocking {
      saveShow(episode(11, 1, null, airedAt = null), episode(21, 2, now))

      assertEquals(listOf(SEASON to 2L, EPISODE to 21L), quick(EPISODE, 21))
    }

  @Test
  fun `marking a whole season skips its episodes`() =
    runBlocking {
      saveShow(episode(11, 1, now), episode(12, 1, now))

      assertEquals(listOf(SHOW to SHOW_ID, SEASON to 1L), quick(SEASON, 11, 12))
    }

  @Test
  fun `a special only asks about the episode`() =
    runBlocking {
      saveShow(episode(1, 0, now), episode(11, 1, now))

      assertEquals(listOf(EPISODE to 1L), quick(EPISODE, 1))
    }

  @Test
  fun `it skips rated items, old watches, disabled movies and types that are off`() =
    runBlocking {
      saveShow(episode(11, 1, now))
      coEvery { local.ratings.getAllByType(any(), "season") } returns listOf(mockk { every { idTmdb } returns 1 })
      every { ratingsSettings.quickRatings } returns everything - EPISODE

      assertEquals(listOf(SHOW to SHOW_ID), quick(EPISODE, 11))

      assertEquals(listOf(MOVIE to MOVIE_ID), quick(MOVIE, MOVIE_ID))
      saveMovie(now.minusDays(8))
      assertEquals(emptyList<Any>(), quick(MOVIE, MOVIE_ID))
      saveMovie(now)
      every { settings.isMoviesEnabled } returns false
      assertEquals(emptyList<Any>(), quick(MOVIE, MOVIE_ID))
    }

  @Test
  fun `a reminder is ready before its missing poster downloads`() =
    runBlocking {
      repository.addReminders(MOVIE, mapOf(MOVIE_ID to now.toMillis()))
      val poster = Image.createUnknown(POSTER).copy(fileUrl = "/poster.jpg", status = ImageStatus.AVAILABLE)
      var first: RatingPrompt? = null
      coEvery { movieImages.findCachedImage(any(), POSTER) } returns Image.createUnknown(POSTER)
      coEvery { movieImages.loadRemoteImage(any(), POSTER) } returns poster

      val loaded = repository
        .loadReminders {
          coVerify(exactly = 0) { movieImages.loadRemoteImage(any(), POSTER) }
          first = it.single()
        }.single()

      assertEquals(loaded.copy(posterUrl = null), first)
      assertEquals(poster.fullFileUrl, loaded.posterUrl)
    }

  @Test
  fun `imported watches wait for the ratings and stay gone after being dismissed`() =
    runBlocking {
      repository.holdImported(MOVIE, mapOf(MOVIE_ID to now.toMillis(), 6L to now.minusDays(8).toMillis()))
      assertEquals(emptyList<Any>(), reminders())

      repository.releaseImported()
      assertEquals(listOf(MOVIE to MOVIE_ID), reminders())

      val prompts = repository.loadReminders()
      repository.dismiss(prompts)
      repository.addReminders(MOVIE, mapOf(MOVIE_ID to now.toMillis()))
      assertEquals(emptyList<Any>(), reminders())

      repository.undoDismiss(prompts)
      assertEquals(prompts, repository.loadReminders())
    }

  @Test
  fun `only the watch that completes a season asks about it`() =
    runBlocking {
      saveShow(episode(11, 1, now), episode(12, 1, null))
      repository.addReminders(EPISODE, mapOf(11L to now.toMillis()))

      saveShow(episode(11, 1, now), episode(12, 1, now))
      assertEquals(listOf(EPISODE to 11L), reminders())

      repository.addReminders(EPISODE, mapOf(12L to now.toMillis()))
      assertEquals(listOf(SHOW to SHOW_ID, SEASON to 1L, EPISODE to 11L, EPISODE to 12L), reminders())
    }

  @Test
  fun `a rewatch doesn't bring back an expired reminder`() =
    runBlocking {
      log["remind:watched:MOVIE"] = mapOf(MOVIE_ID to now.minusDays(8).toMillis())

      assertEquals(emptyList<Any>(), reminders())
    }

  @Test
  fun `moving a watch to an old date takes its reminders away`() =
    runBlocking {
      saveShow(episode(11, 1, now))
      repository.addReminders(EPISODE, mapOf(11L to now.toMillis()))
      repository.addReminders(MOVIE, mapOf(MOVIE_ID to now.toMillis()))
      assertEquals(4, reminders().size)

      saveShow(episode(11, 1, now.minusDays(30)))
      saveMovie(now.minusDays(30))
      assertEquals(emptyList<Any>(), reminders())
    }

  private suspend fun quick(
    type: RatingType,
    vararg ids: Long,
  ) = repository.loadQuickRatings(type, ids.toList()).map { it.type to it.id.id }

  private suspend fun reminders() = repository.loadReminders().map { it.type to it.id.id }

  private fun saveMovie(watchedAt: ZonedDateTime) {
    val movie = mockk<Movie>(relaxed = true) {
      every { idTmdb } returns MOVIE_ID
      every { createdAt } returns watchedAt.toMillis()
    }
    coEvery { local.myMovies.getAll(listOf(MOVIE_ID)) } returns listOf(movie)
    coEvery { local.movies.getById(MOVIE_ID) } returns movie
  }

  private fun saveShow(vararg episodes: Episode) {
    val seasons = episodes.groupBy { it.idSeason }.map { (id, items) ->
      mockk<Season> {
        every { idTmdb } returns id
        every { idShowTmdb } returns SHOW_ID
        every { episodesCount } returns items.size
        every { seasonNumber } returns items.first().seasonNumber
        every { isWatched } returns items.all { it.isWatched }
      }
    }
    coEvery { local.seasons.getAllByShowId(SHOW_ID) } returns seasons
    coEvery { local.seasons.getAll(any()) } answers { seasons.filter { it.idTmdb in firstArg<List<Long>>() } }
    coEvery { local.episodes.getAllByShowId(SHOW_ID) } returns episodes.toList()
    coEvery { local.episodes.getAllForSeason(any()) } answers { episodes.filter { it.idSeason == firstArg<Long>() } }
    coEvery { local.episodes.getAll(any<List<Long>>()) } answers {
      episodes.filter { it.idTmdb in firstArg<List<Long>>() }
    }
  }

  private fun episode(
    id: Long,
    season: Int,
    watchedAt: ZonedDateTime?,
    airedAt: ZonedDateTime? = now.minusDays(40),
  ) = Episode(id, season.toLong(), SHOW_ID, season, 1, null, "", "", airedAt, 0F, 0, 0, watchedAt != null, watchedAt)

  private companion object {
    const val SHOW_ID = 9L
    const val MOVIE_ID = 5L
  }
}
