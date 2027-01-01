package com.michaldrabik.ui_progress.history.usecases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common_test.UnconfinedCoroutineDispatchers
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.data_local.database.model.Season
import com.michaldrabik.repository.mappers.EpisodeMapper
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.mappers.SeasonMapper
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.HistoryPeriod
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_progress.history.entities.HistoryListItem
import com.michaldrabik.ui_progress.history.utilities.groupers.HistoryItemsGrouper
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class GetHistoryItemsCaseTest {

  private val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)))
  private val season = Season(
    idTmdb = 10,
    idShowTmdb = 1,
    seasonNumber = 1,
    seasonTitle = "",
    seasonOverview = "",
    seasonFirstAired = nowUtc(),
    episodesCount = 1,
    episodesAiredCount = 1,
    rating = 0F,
    isWatched = true,
  )
  private val episode = Episode(
    idTmdb = 100,
    idSeason = 10,
    idShowTmdb = 1,
    seasonNumber = 1,
    episodeNumber = 1,
    episodeNumberAbs = null,
    episodeOverview = "",
    title = "",
    firstAired = nowUtc(),
    rating = 0F,
    runtime = 0,
    votesCount = 0,
    isWatched = true,
    lastWatchedAt = nowUtc(),
  )

  @Test
  fun `episodes of a show that's no longer on any list stay in History`() =
    runTest {
      val episodeMapper = EpisodeMapper()
      val items = GetHistoryItemsCase(
        dispatchers = UnconfinedCoroutineDispatchers(),
        localSource = mockk<LocalDataSource> {
          coEvery { episodes.getAllWatchedForShows(listOf(1), any(), any()) } returns listOf(episode)
          coEvery { seasons.getAllByShowsIds(listOf(1)) } returns listOf(season)
        },
        showsRepository = mockk<ShowsRepository> {
          coEvery { myShows.loadAll() } returns emptyList()
          coEvery { watchlistShows.loadAll() } returns emptyList()
          coEvery { myShows.loadHistory() } returns listOf(show)
        },
        translationsRepository = mockk { every { getLanguage() } returns "en" },
        settingsRepository = mockk<SettingsRepository> {
          every { filters.historyShowsPeriod } returns HistoryPeriod.ALL_TIME
        },
        imagesProvider = mockk(relaxed = true),
        dateFormatProvider = mockk(relaxed = true),
        mappers = mockk<Mappers> {
          every { this@mockk.episode } returns episodeMapper
          every { this@mockk.season } returns SeasonMapper(episodeMapper)
        },
        grouper = HistoryItemsGrouper(),
      ).loadItems()

      assertThat(items.filterIsInstance<HistoryListItem.Episode>().map { it.show }).containsExactly(show)
    }
}
