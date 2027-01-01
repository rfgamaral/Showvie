package com.michaldrabik.ui_my_shows.myshows.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common_test.UnconfinedCoroutineDispatchers
import com.michaldrabik.data_local.database.model.Season
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType.POSTER
import com.michaldrabik.ui_model.MyShowsSection
import com.michaldrabik.ui_model.MyShowsSection.FINISHED
import com.michaldrabik.ui_model.MyShowsSection.WATCHING
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.ShowStatus
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_my_shows.myshows.helpers.MyShowsItemSorter
import com.michaldrabik.ui_my_shows.myshows.recycler.MyShowsItem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MyShowsLoadShowsCaseTest {

  private val show = Show.EMPTY.copy(
    ids = Ids.EMPTY.copy(tmdb = IdTmdb(1)),
    status = ShowStatus.ENDED,
    airedEpisodes = 20,
  )
  private val watchedSeason = season(number = 1, isWatched = true)
  private val unwatchedSeason = season(number = 2, isWatched = false)

  @Test
  fun `a removed show with only some seasons stored isn't finished`() {
    assertThat(isListed(FINISHED, listOf(watchedSeason))).isFalse()
  }

  @Test
  fun `a removed show with every season watched is finished`() {
    assertThat(isListed(FINISHED, listOf(watchedSeason, unwatchedSeason.copy(isWatched = true)))).isTrue()
  }

  @Test
  fun `only shows in My Shows are being watched`() {
    val seasons = listOf(watchedSeason, unwatchedSeason)

    assertThat(isListed(WATCHING, seasons, trackedIds = setOf(1))).isTrue()
    assertThat(isListed(WATCHING, seasons)).isFalse()
  }

  @Test
  fun `each show follows the spoiler choices of the lists it's in`() =
    runTest {
      val showsRepository = mockk<ShowsRepository> {
        coEvery { watchlistShows.loadAllIds() } returns listOf(2, 5)
        coEvery { hiddenShows.loadAllIds() } returns listOf(3)
      }
      val settings = mockk<SettingsRepository> {
        every { spoilers.getAll() } returns SpoilersSettings.INITIAL.copy(
          isMyShowsRatingsHidden = true,
          isWatchlistShowsHidden = true,
          isHiddenShowsRatingsHidden = true,
          isNotCollectedShowsHidden = true,
        )
      }

      val spoilers = createCase(settings, showsRepository).loadSpoilers(
        shows = (1L..5L).map { show.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(it))) },
        trackedIds = setOf(1, 5),
      )

      assertThat(spoilers.filterValues { it.isSpoilerHidden }.keys).containsExactly(2L, 4L, 5L)
      assertThat(spoilers.filterValues { it.isSpoilerRatingsHidden }.keys).containsExactly(1L, 3L, 5L)
    }

  private fun createCase(
    settingsRepository: SettingsRepository,
    showsRepository: ShowsRepository = mockk(),
  ) = MyShowsLoadShowsCase(
    dispatchers = UnconfinedCoroutineDispatchers(),
    sorter = MyShowsItemSorter(),
    showsRepository = showsRepository,
    settingsRepository = settingsRepository,
    localSource = mockk(),
  )

  private fun isListed(
    section: MyShowsSection,
    seasons: List<Season>,
    trackedIds: Set<Long> = emptySet(),
  ): Boolean {
    val settings = mockk<SettingsRepository> {
      every { filters.myShowsType } returns section
      every { sorting.myShowsAllSortOrder } returns SortOrder.NAME
      every { sorting.myShowsAllSortType } returns SortType.ASCENDING
    }
    val item = MyShowsItem(
      type = MyShowsItem.Type.ALL_SHOWS_ITEM,
      header = null,
      recentsSection = null,
      show = show,
      image = Image.createUnavailable(POSTER),
      isLoading = false,
      spoilers = MyShowsItem.Spoilers(
        isSpoilerHidden = false,
        isSpoilerRatingsHidden = false,
        isSpoilerTapToReveal = false,
      ),
    )

    return createCase(settings)
      .filterSectionShows(
        allShows = listOf(item),
        allSeasons = seasons,
        trackedIds = trackedIds,
        networks = emptyList(),
        genres = emptyList(),
      ).isNotEmpty()
  }

  private fun season(
    number: Int,
    isWatched: Boolean,
  ) = Season(
    idTmdb = number.toLong(),
    idShowTmdb = 1,
    seasonNumber = number,
    seasonTitle = "",
    seasonOverview = "",
    seasonFirstAired = nowUtc().minusYears(1),
    episodesCount = 10,
    episodesAiredCount = 10,
    rating = 0F,
    isWatched = isWatched,
  )
}
