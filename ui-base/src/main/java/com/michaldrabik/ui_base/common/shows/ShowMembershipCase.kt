package com.michaldrabik.ui_base.common.shows

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_base.notifications.AnnouncementManager
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.WatchlistAddition
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.Season as SeasonDb

@ViewModelScoped
class ShowMembershipCase @Inject constructor(
  private val settings: SettingsRepository,
  private val quickSyncManager: QuickSyncManager,
  private val onHold: OnHoldItemsRepository,
  private val dispatchers: CoroutineDispatchers,
  private val localSource: LocalDataSource,
  private val mappers: Mappers,
  private val transactions: TransactionsProvider,
  private val showsRepository: ShowsRepository,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val announcementManager: AnnouncementManager,
) {

  suspend fun getAllIds() =
    withContext(dispatchers.IO) {
      val (myShows, watchlistShows) = awaitAll(
        async { showsRepository.myShows.loadAllIds() },
        async { showsRepository.watchlistShows.loadAllIds() },
      )
      Pair(myShows, watchlistShows)
    }

  suspend fun isMyShows(show: Show) = showsRepository.myShows.exists(show.ids.tmdb)

  suspend fun isWatchlist(show: Show) = showsRepository.watchlistShows.exists(show.ids.tmdb)

  suspend fun hasHistory(show: Show) = localSource.episodes.getWatchedCount(show.tmdbId) > 0

  suspend fun resumeDropped(show: Show) =
    withContext(dispatchers.IO) {
      transactions.withTransaction {
        if (!showsRepository.hiddenShows.exists(show.ids.tmdb)) return@withTransaction
        val lastWatch = localSource.episodes.getLatestWatchTime(show.tmdbId)
        val firstWatch = localSource.episodes.getFirstWatchTime(show.tmdbId)
        showsRepository.myShows.insert(show.ids.tmdb, lastWatch ?: 0L, addedAt = firstWatch)
        quickSyncManager.clearHiddenShows(listOf(show.tmdbId))
        quickSyncManager.scheduleStatus(show.tmdbId, onHold = false, remove = true)
      }
      announcementManager.refreshShowsAnnouncements()
    }

  suspend fun watchlistAddition(show: Show): WatchlistAddition {
    val option = settings.watchlistAddition
    if (option == WatchlistAddition.NO || isWatchlist(show)) return WatchlistAddition.NO
    return if (hasHistory(show)) WatchlistAddition.NO else option
  }

  suspend fun addToMyShows(
    show: Show,
    seasons: List<Season>,
    includeWatchlist: Boolean,
  ) = withContext(dispatchers.IO + NonCancellable) {
    val added = transactions.withTransaction {
      if (showsRepository.hiddenShows.exists(show.ids.tmdb)) quickSyncManager.clearHiddenShows(listOf(show.tmdbId))
      val lastWatchedAt = localSource.episodes.getLatestWatchTime(show.tmdbId) ?: 0L
      showsRepository.myShows.insert(show.ids.tmdb, lastWatchedAt)
      storeSeasons(show, seasons)
      val add = includeWatchlist && !isWatchlist(show) && !hasHistory(show)
      if (add) showsRepository.watchlistShows.insert(show.ids.tmdb)
      add
    }

    if (added) quickSyncManager.scheduleShowsWatchlist(listOf(show.tmdbId))
    announcementManager.refreshShowsAnnouncements()
  }

  suspend fun addToWatchlist(
    show: Show,
    seasons: List<Season> = emptyList(),
  ) = withContext(dispatchers.IO + NonCancellable) {
    transactions.withTransaction {
      if (showsRepository.hiddenShows.exists(show.ids.tmdb)) quickSyncManager.clearHiddenShows(listOf(show.tmdbId))
      showsRepository.watchlistShows.insert(show.ids.tmdb)
      if (seasons.isNotEmpty() && !isMyShows(show)) storeSeasons(show, seasons)
    }
    quickSyncManager.scheduleShowsWatchlist(listOf(show.tmdbId))
    announcementManager.refreshShowsAnnouncements()
  }

  suspend fun removeFromWatchlist(show: Show) =
    withContext(dispatchers.IO) {
      showsRepository.watchlistShows.delete(show.ids.tmdb)
      if (!isMyShows(show)) pinnedItemsRepository.removePinnedItem(show)
      announcementManager.refreshShowsAnnouncements()
    }

  suspend fun storeSeasons(
    show: Show,
    seasons: List<Season>,
  ) = transactions.withTransaction {
    val watched = localSource.episodes.getAllWatchedForShows(listOf(show.tmdbId)).associateBy { it.idTmdb }
    localSource.seasons.upsert(
      seasons.map { season ->
        val watchedCount = season.episodes.count { it.ids.tmdb.id in watched }
        mappers.season.toDatabase(season, show.ids.tmdb, watchedCount > 0 && watchedCount == season.episodeCount)
      },
    )
    localSource.episodes.upsert(
      seasons.flatMap { season ->
        season.episodes.map { episode ->
          val previous = watched[episode.ids.tmdb.id]
          mappers.episode.toDatabase(episode, season, show.ids.tmdb, previous != null, previous?.lastWatchedAt)
        }
      },
    )
  }

  suspend fun removeFromMyShows(
    show: Show,
    removeLocalData: Boolean,
  ) = withContext(dispatchers.IO) {
    transactions.withTransaction {
      showsRepository.myShows.delete(show.ids.tmdb)
      if (onHold.isOnHold(show)) {
        onHold.removeItem(show)
        quickSyncManager.scheduleStatus(show.tmdbId, onHold = false, remove = true)
      }

      if (removeLocalData && !isWatchlist(show)) {
        localSource.episodes.deleteAllUnwatchedForShow(show.tmdbId)
        val seasons = localSource.seasons.getAllByShowId(show.tmdbId)
        val episodes = localSource.episodes.getAllByShowId(show.tmdbId)
        val toDelete = mutableListOf<SeasonDb>()
        seasons.forEach { season ->
          if (episodes.none { it.idSeason == season.idTmdb }) {
            toDelete.add(season)
          }
        }
        localSource.seasons.delete(toDelete)
      }

      pinnedItemsRepository.removePinnedItem(show)
      announcementManager.refreshShowsAnnouncements()
    }
  }
}
