package com.michaldrabik.ui_progress.progress.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.extensions.nowUtc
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

  private suspend fun nextEpisode(
    type: ProgressNextEpisodeType,
    lastSeason: Int,
    lastEpisode: Int,
  ): Pair<Int, Int>? {
    val localSource = mockk<LocalDataSource>(relaxed = true)
    val shows = mockk<ShowsRepository>()
    val settings = mockk<SettingsRepository>(relaxed = true)
    val filters = mockk<ProgressFiltersCase>()
    val mappers = mockk<Mappers>(relaxed = true)

    coEvery { shows.myShows.loadAll() } returns listOf(show)
    coEvery { localSource.episodes.getLastWatched(1) } returns watched
    coEvery { localSource.episodes.getNextUnwatched(1, any(), any(), any(), any()) } returns null
    coEvery { localSource.episodes.getNextUnwatched(1, any(), any(), lastSeason, lastEpisode) } returns aired
    every { mappers.episode } returns EpisodeMapper()
    every { filters.active } returns null
    every { settings.progressNextEpisodeType } returns type
    every { settings.progressPercentType } returns ProgressType.AIRED
    every { settings.progressUpcomingDays } returns 30
    every { settings.isProgressUpcomingCollapsed } returns false
    every { settings.sorting.progressShowsSortOrder } returns SortOrder.NAME
    every { settings.sorting.progressShowsSortType } returns SortType.ASCENDING

    val items = ProgressItemsCase(
      dispatchers = UnconfinedCoroutineDispatchers(),
      localSource = localSource,
      mappers = mappers,
      showsRepository = shows,
      translationsRepository = mockk(relaxed = true) { every { getLanguage() } returns "en" },
      settingsRepository = settings,
      filtersCase = filters,
      pinnedItemsRepository = mockk(relaxed = true),
      onHoldItemsRepository = mockk(relaxed = true),
      ratingsRepository = mockk(relaxed = true),
      imagesProvider = mockk(relaxed = true),
      dateFormatProvider = mockk(relaxed = true),
      sorter = ProgressItemsSorter(),
    ).loadItems(searchQuery = "")

    return items
      .filterIsInstance<ProgressListItem.Episode>()
      .singleOrNull()
      ?.episode
      ?.let { it.season to it.number }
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
