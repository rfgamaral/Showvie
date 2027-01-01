package com.michaldrabik.ui_progress.progress.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common_test.UnconfinedCoroutineDispatchers
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.repository.mappers.EpisodeMapper
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.ProgressNextEpisodeType
import com.michaldrabik.ui_model.ProgressNextEpisodeType.LAST_WATCHED
import com.michaldrabik.ui_model.ProgressNextEpisodeType.OLDEST
import com.michaldrabik.ui_model.ProgressType
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_progress.helpers.ProgressItemsSorter
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ProgressItemsCaseTest {

  private val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)))
  private val watched = episode(season = 3, number = 1, airedInDays = -30).copy(isWatched = true)
  private val aired = episode(season = 3, number = 2, airedInDays = -20)
  private val upcoming = episode(season = 3, number = 2, airedInDays = 10)
  private val distant = episode(season = 1, number = 1, airedInDays = 60)

  @Test
  fun `Last watched episode continues after the latest watch`() =
    runTest {
      assertThat(nextEpisode(LAST_WATCHED, lastSeason = 3, lastEpisode = 1)).isEqualTo(3 to 2)
    }

  @Test
  fun `Oldest unwatched episode ignores the latest watch`() =
    runTest {
      assertThat(nextEpisode(OLDEST, lastSeason = 0, lastEpisode = 0)).isEqualTo(3 to 2)
    }

  @Test
  fun `an unstarted show premiering after the Upcoming limit goes to Later`() =
    runTest {
      val (header, item) = unstartedShow(premiere = distant)

      assertThat((header as ProgressListItem.Header).type).isEqualTo(ProgressListItem.Header.Type.LATER)
      assertThat((item as ProgressListItem.Episode).episode?.number).isEqualTo(1)
    }

  @Test
  fun `an unstarted show without a date goes to Later`() =
    runTest {
      val (header, item) = unstartedShow(premiere = null)

      assertThat((header as ProgressListItem.Header).type).isEqualTo(ProgressListItem.Header.Type.LATER)
      assertThat((item as ProgressListItem.Episode).episode).isNull()
    }

  @Test
  fun `an unstarted show premiering within the Upcoming limit goes to Upcoming`() =
    runTest {
      val (header, _) = unstartedShow(premiere = upcoming)

      assertThat((header as ProgressListItem.Header).type).isEqualTo(ProgressListItem.Header.Type.UPCOMING)
    }

  @Test
  fun `a started show with nothing to watch stays out of Progress`() =
    runTest {
      for (type in ProgressNextEpisodeType.entries) {
        assertThat(loadItems(caughtUpShow(), type).filterNot { it is ProgressListItem.Filters }).isEmpty()
      }
    }

  @Test
  fun `a caught-up show on hold stays in Progress but not on the widget`() =
    runTest {
      val localSource = caughtUpShow()

      val (header, item) = loadItems(localSource, isOnHold = true).filterNot { it is ProgressListItem.Filters }
      val widgetItems = loadItems(localSource, isOnHold = true, isWidget = true)

      assertThat((header as ProgressListItem.Header).type).isEqualTo(ProgressListItem.Header.Type.ON_HOLD)
      assertThat((item as ProgressListItem.Episode).episode).isNull()
      assertThat(widgetItems.filterIsInstance<ProgressListItem.Episode>()).isEmpty()
    }

  private suspend fun nextEpisode(
    type: ProgressNextEpisodeType,
    lastSeason: Int,
    lastEpisode: Int,
  ): Pair<Int, Int>? {
    val localSource = caughtUpShow()
    coEvery { localSource.episodes.getNextUnwatched(1, any(), any(), lastSeason, lastEpisode) } returns aired

    return loadItems(localSource, type)
      .filterIsInstance<ProgressListItem.Episode>()
      .singleOrNull()
      ?.episode
      ?.let { it.season to it.number }
  }

  private fun caughtUpShow(): LocalDataSource {
    val localSource = mockk<LocalDataSource>(relaxed = true)
    coEvery { localSource.episodes.getLastWatched(1) } returns watched
    coEvery { localSource.episodes.getNextUnwatched(1, any(), any(), any(), any()) } returns null
    return localSource
  }

  private suspend fun unstartedShow(premiere: Episode?): List<ProgressListItem> {
    val localSource = mockk<LocalDataSource>(relaxed = true)
    coEvery { localSource.episodes.getLastWatched(1) } returns null
    coEvery { localSource.episodes.getNextUnwatched(1, any(), any(), 0, 0) } answers {
      premiere?.takeIf { it.firstAired!!.toMillis() <= thirdArg<Long>() }
    }

    return loadItems(localSource).filterNot { it is ProgressListItem.Filters }
  }

  private suspend fun loadItems(
    localSource: LocalDataSource,
    type: ProgressNextEpisodeType = LAST_WATCHED,
    isOnHold: Boolean = false,
    isWidget: Boolean = false,
  ): List<ProgressListItem> {
    val shows = mockk<ShowsRepository>()
    val settings = mockk<SettingsRepository>(relaxed = true)
    val filters = mockk<ProgressFiltersCase>()
    val mappers = mockk<Mappers>(relaxed = true)

    coEvery { shows.myShows.loadAll() } returns listOf(show)
    every { mappers.episode } returns EpisodeMapper()
    every { filters.active } returns null
    every { settings.progressNextEpisodeType } returns type
    every { settings.progressPercentType } returns ProgressType.AIRED
    every { settings.progressUpcomingDays } returns 30
    every { settings.isProgressUpcomingCollapsed } returns false
    every { settings.isProgressLaterCollapsed } returns false
    every { settings.isProgressOnHoldCollapsed } returns false
    every { settings.sorting.progressShowsSortOrder } returns SortOrder.NAME
    every { settings.sorting.progressShowsSortType } returns SortType.ASCENDING

    return ProgressItemsCase(
      dispatchers = UnconfinedCoroutineDispatchers(),
      localSource = localSource,
      mappers = mappers,
      showsRepository = shows,
      translationsRepository = mockk(relaxed = true) { every { getLanguage() } returns "en" },
      settingsRepository = settings,
      filtersCase = filters,
      pinnedItemsRepository = mockk(relaxed = true),
      onHoldItemsRepository = mockk { every { isOnHold(show) } returns isOnHold },
      ratingsRepository = mockk(relaxed = true),
      imagesProvider = mockk(relaxed = true),
      dateFormatProvider = mockk(relaxed = true),
      sorter = ProgressItemsSorter(),
    ).loadItems(searchQuery = "", isWidget = isWidget)
  }

  private fun episode(
    season: Int,
    number: Int,
    airedInDays: Long,
  ) = Episode(
    idTmdb = season * 100L + number,
    idSeason = season.toLong(),
    idShowTmdb = 1,
    seasonNumber = season,
    episodeNumber = number,
    episodeNumberAbs = null,
    episodeOverview = "",
    title = "",
    firstAired = nowUtc().plusDays(airedInDays),
    rating = 0F,
    runtime = 0,
    votesCount = 0,
    isWatched = false,
    lastWatchedAt = null,
  )
}
