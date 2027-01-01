package com.michaldrabik.ui_backup.features.export.runners

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.dateIsoStringFromMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.FIRST_SHOW_WATCH
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.shows.ratings.ShowsRatingsRepository
import com.michaldrabik.ui_backup.model.BackupEpisode
import com.michaldrabik.ui_backup.model.BackupEpisodeRating
import com.michaldrabik.ui_backup.model.BackupSeasonRating
import com.michaldrabik.ui_backup.model.BackupShow
import com.michaldrabik.ui_backup.model.BackupShowRating
import com.michaldrabik.ui_backup.model.BackupShows
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

internal class BackupExportShowsRunner @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val localSource: LocalDataSource,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val onHoldItemsRepository: OnHoldItemsRepository,
  private val ratingsRepository: ShowsRatingsRepository,
) : BackupExportRunner<BackupShows>() {

  override suspend fun run(): BackupShows {
    Timber.d("Initialized.")
    return runExport()
      .also {
        Timber.d("Success.")
      }
  }

  private suspend fun runExport(): BackupShows =
    withContext(dispatchers.IO) {
      val backupShowsCollection = exportShowsCollection()
      val backupShowsProgress = exportShowsProgress()
      val backupEpisodesProgress = exportEpisodesProgress(backupShowsCollection.collectionHistory)

      val backupShowsRatings = exportShowsRatings()
      val backupSeasonsRatings = exportSeasonsRatings()
      val backupEpisodesRatings = exportEpisodesRatings()

      BackupShows(
        collectionHistory = backupShowsCollection.collectionHistory,
        collectionWatchlist = backupShowsCollection.collectionWatchlist,
        collectionHidden = backupShowsCollection.collectionHidden,
        progressEpisodes = backupEpisodesProgress.progressEpisodes,
        progressFirstWatches = backupEpisodesProgress.progressFirstWatches,
        progressPinned = backupShowsProgress.progressPinned,
        progressOnHold = backupShowsProgress.progressOnHold,
        ratingsShows = backupShowsRatings.ratingsShows,
        ratingsSeasons = backupSeasonsRatings.ratingsSeasons,
        ratingsEpisodes = backupEpisodesRatings.ratingsEpisodes,
      )
    }

  private suspend fun exportShowsCollection(): BackupShows =
    withContext(dispatchers.IO) {
      val myShowsAsync = async { localSource.myShows.getForBackup() }
      val watchlistShowsAsync = async { localSource.watchlistShows.getAll() }
      val hiddenShowsAsync = async { localSource.archiveShows.getAll() }

      val myShows = myShowsAsync.await()
      val watchlistShows = watchlistShowsAsync.await()
      val hiddenShows = hiddenShowsAsync.await()

      val collectionMyShows = myShows.map {
        BackupShow(
          tmdbId = it.idTmdb,
          title = it.title,
          addedAt = dateIsoStringFromMillis(it.addedAt),
          updatedAt = dateIsoStringFromMillis(it.lastWatchedAt ?: 0L),
          firstWatchedAt = it.firstWatchedAt?.let(::dateIsoStringFromMillis),
        )
      }
      val collectionWatchlist = watchlistShows.map {
        BackupShow(
          tmdbId = it.idTmdb,
          title = it.title,
          addedAt = dateIsoStringFromMillis(it.createdAt),
          updatedAt = dateIsoStringFromMillis(it.updatedAt),
        )
      }
      val collectionHidden = hiddenShows.map {
        BackupShow(
          tmdbId = it.idTmdb,
          title = it.title,
          addedAt = dateIsoStringFromMillis(it.createdAt),
          updatedAt = dateIsoStringFromMillis(it.updatedAt),
        )
      }

      BackupShows(
        collectionHistory = collectionMyShows,
        collectionWatchlist = collectionWatchlist,
        collectionHidden = collectionHidden,
      )
    }

  private suspend fun exportEpisodesProgress(myShows: List<BackupShow>): BackupShows =
    withContext(dispatchers.IO) {
      val watchedEpisodes = localSource.episodes.getAllWatched()
      val progressEpisodes = watchedEpisodes.map { episode ->
        BackupEpisode(
          tmdbId = episode.idTmdb,
          showTmdbId = episode.idShowTmdb,
          episodeNumber = episode.episodeNumber,
          seasonNumber = episode.seasonNumber,
          addedAt = episode.lastWatchedAt?.let { dateIsoStringFromMillis(it.toMillis()) },
        )
      }

      val untrackedIds = watchedEpisodes.map { it.idShowTmdb }.toSet() - myShows.map { it.tmdbId }.toSet()
      val firstWatches = localSource.mdbListSyncLog
        .get(FIRST_SHOW_WATCH)
        .filter { it.id in untrackedIds }
        .associate { it.id to dateIsoStringFromMillis(it.version) }

      BackupShows(
        progressEpisodes = progressEpisodes,
        progressFirstWatches = firstWatches,
      )
    }

  private suspend fun exportShowsProgress(): BackupShows =
    withContext(dispatchers.IO) {
      val pinnedIds = pinnedItemsRepository.getAllShows()
      val onHoldIds = onHoldItemsRepository.getAll().map { it.id }
      BackupShows(
        progressPinned = pinnedIds,
        progressOnHold = onHoldIds,
      )
    }

  // Ratings

  private suspend fun exportShowsRatings(): BackupShows =
    withContext(dispatchers.IO) {
      val ratings = ratingsRepository.loadShowsRatings()

      val showsRatings = ratings.map {
        BackupShowRating(
          tmdbId = it.idTmdb.id,
          rating = it.rating,
          ratedAt = dateIsoStringFromMillis(it.ratedAt.toMillis()),
        )
      }

      BackupShows(
        ratingsShows = showsRatings,
      )
    }

  private suspend fun exportSeasonsRatings(): BackupShows =
    withContext(dispatchers.IO) {
      val ratings = ratingsRepository.loadSeasonsRatings()
      val seasons = localSource.seasons.getAll(ratings.map { it.idTmdb })

      val seasonsRatings = ratings.map { rating ->
        val season = seasons.find { it.idTmdb == rating.idTmdb }
        val showTmdbId = rating.idShowTmdb ?: season?.idShowTmdb ?: -1

        BackupSeasonRating(
          tmdbId = rating.idTmdb,
          showTmdbId = showTmdbId,
          seasonNumber = rating.seasonNumber ?: -1,
          rating = rating.rating,
          ratedAt = dateIsoStringFromMillis(rating.ratedAt.toMillis()),
        )
      }

      BackupShows(
        ratingsSeasons = seasonsRatings,
      )
    }

  private suspend fun exportEpisodesRatings(): BackupShows =
    withContext(dispatchers.IO) {
      val ratings = ratingsRepository.loadEpisodesRatings()
      val episodes = localSource.episodes.getAll(ratings.map { it.idTmdb })

      val episodesRatings = ratings.map { rating ->
        val episode = episodes.find { it.idTmdb == rating.idTmdb }

        BackupEpisodeRating(
          tmdbId = rating.idTmdb,
          showTmdbId = rating.idShowTmdb ?: episode?.idShowTmdb ?: -1,
          seasonNumber = rating.seasonNumber ?: -1,
          episodeNumber = rating.episodeNumber ?: -1,
          rating = rating.rating,
          ratedAt = dateIsoStringFromMillis(rating.ratedAt.toMillis()),
        )
      }

      BackupShows(
        ratingsEpisodes = episodesRatings,
      )
    }
}
