package com.michaldrabik.ui_my_shows.myshows.cases

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.Season
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.utilities.extensions.removeDiacritics
import com.michaldrabik.ui_model.MyShowsSection.FINISHED
import com.michaldrabik.ui_model.MyShowsSection.UPCOMING
import com.michaldrabik.ui_model.MyShowsSection.WATCHING
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.ShowStatus.RETURNING
import com.michaldrabik.ui_my_shows.myshows.helpers.MyShowsItemSorter
import com.michaldrabik.ui_my_shows.myshows.recycler.MyShowsItem
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.withContext
import javax.inject.Inject

@ViewModelScoped
class MyShowsLoadShowsCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val sorter: MyShowsItemSorter,
  private val showsRepository: ShowsRepository,
  private val settingsRepository: SettingsRepository,
  private val localSource: LocalDataSource,
) {

  suspend fun loadAllShows() =
    withContext(dispatchers.IO) {
      showsRepository.myShows.loadHistory()
    }

  suspend fun loadTrackedIds() =
    withContext(dispatchers.IO) {
      showsRepository.myShows.loadAllIds().toSet()
    }

  suspend fun loadSpoilers(
    shows: List<Show>,
    trackedIds: Set<Long>,
  ): Map<Long, MyShowsItem.Spoilers> =
    withContext(dispatchers.IO) {
      val settings = settingsRepository.spoilers.getAll()
      val watchlistIds = showsRepository.watchlistShows.loadAllIds().toSet()
      val hiddenIds = showsRepository.hiddenShows.loadAllIds().toSet()

      shows.associate { show ->
        val isMyShow = show.tmdbId in trackedIds
        val isWatchlist = show.tmdbId in watchlistIds
        val isHidden = show.tmdbId in hiddenIds
        val isNotCollected = !isMyShow && !isWatchlist && !isHidden

        show.tmdbId to MyShowsItem.Spoilers(
          isSpoilerHidden = (isMyShow && settings.isMyShowsHidden) ||
            (isWatchlist && settings.isWatchlistShowsHidden) ||
            (isHidden && settings.isHiddenShowsHidden) ||
            (isNotCollected && settings.isNotCollectedShowsHidden),
          isSpoilerRatingsHidden = (isMyShow && settings.isMyShowsRatingsHidden) ||
            (isWatchlist && settings.isWatchlistShowsRatingsHidden) ||
            (isHidden && settings.isHiddenShowsRatingsHidden) ||
            (isNotCollected && settings.isNotCollectedShowsRatingsHidden),
          isSpoilerTapToReveal = settings.isTapToReveal,
        )
      }
    }

  suspend fun loadSeasonsForShows(
    tmdbIds: List<Long>,
    buffer: MutableList<Season> = mutableListOf(),
  ): List<Season> =
    withContext(dispatchers.IO) {
      val batch = tmdbIds.take(500)
      if (batch.isEmpty()) {
        return@withContext buffer
      }

      val seasons = localSource.seasons
        .getAllByShowsIds(batch)
        .filter { it.seasonNumber != 0 }
      buffer.addAll(seasons)

      loadSeasonsForShows(tmdbIds.filter { it !in batch }, buffer)
    }

  fun filterSectionShows(
    allShows: List<MyShowsItem>,
    allSeasons: List<Season>,
    trackedIds: Set<Long>,
    searchQuery: String? = null,
    networks: List<String>,
    genres: List<String>,
  ): List<MyShowsItem> {
    val shows = allShows
      .filter { showItem ->
        val seasons = allSeasons.filter { it.idShowTmdb == showItem.show.tmdbId }
        val airedSeasons = seasons.filter { it.seasonFirstAired?.isBefore(nowUtc()) == true }
        val isTracked = showItem.show.tmdbId in trackedIds
        val hasAllSeasons = isTracked || seasons.sumOf { it.episodesCount } >= showItem.show.airedEpisodes

        when (val type = settingsRepository.filters.myShowsType) {
          WATCHING -> {
            isTracked && airedSeasons.any { !it.isWatched }
          }
          FINISHED -> {
            type.allowedStatuses.contains(showItem.show.status) && hasAllSeasons && seasons.all { it.isWatched }
          }
          UPCOMING -> {
            type.allowedStatuses.contains(showItem.show.status) ||
              (showItem.show.status == RETURNING && hasAllSeasons && airedSeasons.all { it.isWatched })
          }
          else -> {
            true
          }
        }
      }

    return shows
      .filterByQuery(searchQuery)
      .filterByNetwork(networks)
      .filterByGenre(genres)
      .sortedWith(
        sorter.sort(
          sortOrder = settingsRepository.sorting.myShowsAllSortOrder,
          sortType = settingsRepository.sorting.myShowsAllSortType,
        ),
      )
  }

  private fun List<MyShowsItem>.filterByQuery(query: String?) =
    when {
      query.isNullOrBlank() -> this
      else -> this.filter {
        it.show.title
          .removeDiacritics()
          .contains(query, true) ||
          it.translation
            ?.title
            ?.removeDiacritics()
            ?.contains(query, true) == true
      }
    }

  private fun List<MyShowsItem>.filterByNetwork(networks: List<String>) =
    filter { networks.isEmpty() || it.show.network in networks }

  private fun List<MyShowsItem>.filterByGenre(genres: List<String>) =
    filter { genres.isEmpty() || it.show.genres.any { genre -> genre.lowercase() in genres } }
}
