package com.michaldrabik.ui_backup.features.import_.runners

import com.michaldrabik.common.Mode
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.ArchiveShow
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncLog.Companion.FIRST_SHOW_WATCH
import com.michaldrabik.data_local.database.model.MyShow
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.data_local.database.model.WatchlistShow
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.repository.shows.ratings.ShowsRatingsRepository
import com.michaldrabik.ui_backup.features.import_.model.BackupImportStatus.Importing
import com.michaldrabik.ui_backup.model.BackupShows
import com.michaldrabik.ui_model.IdTmdb
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

internal class BackupImportShowsRunner @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val localSource: LocalDataSource,
  private val catalog: SyncCatalog,
  private val showsRepository: ShowsRepository,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val onHoldItemsRepository: OnHoldItemsRepository,
  private val ratingsRepository: ShowsRatingsRepository,
  private val episodesManager: EpisodesManager,
) : BackupImportRunner<BackupShows>() {

  override suspend fun run(backup: BackupShows) {
    Timber.d("Initialized.")
    runImport(backup)
      .also {
        Timber.d("Success.")
      }
  }

  private suspend fun runImport(backup: BackupShows) {
    withContext(dispatchers.IO) {
      importShowsCollection(backup)
      val firstWatches = backup.collectionHistory.associate { it.tmdbId to it.firstWatchedAt } +
        backup.progressFirstWatches
      for ((showId, episodes) in backup.progressEpisodes.groupBy { it.showTmdbId }) {
        val watched = episodes.associate { it.tmdbId to it.addedAt?.toUtcDateTime() }
        catalog.ensureEpisodes(showId, watched.keys)
        episodesManager.mergeWatchedEpisodes(showId, watched)
        val first = firstWatches[showId]?.toUtcDateTime()?.toMillis() ?: continue
        val current = localSource.episodes.getFirstWatchTime(showId)
        if (current == null || first < current) {
          localSource.mdbListSyncLog.record(listOf(MdbListSyncLog(FIRST_SHOW_WATCH, showId, first)))
        }
      }

      importShowsPinned(backup)
      importShowsOnHold(backup)

      importShowsRatings(backup)
      importSeasonsRatings(backup)
      importEpisodesRatings(backup)
    }
  }

  private suspend fun importShowsCollection(backup: BackupShows) {
    withContext(dispatchers.IO) {
      val tracked = showsRepository.myShows.loadAllIds()
      val watchlist = showsRepository.watchlistShows.loadAllIds()
      val hidden = showsRepository.hiddenShows.loadAllIds()

      importMyShows(backup, tracked + hidden)
      importWatchlistShows(backup, watchlist + hidden)
      importHiddenShows(backup, tracked + watchlist + hidden)
    }
  }

  private suspend fun importMyShows(
    backupShows: BackupShows,
    localCollection: List<Long>,
  ) {
    for (show in backupShows.collectionHistory) {
      Timber.d("Importing show ${show.tmdbId} ...")
      statusListener?.invoke(Importing(show.title))

      if (show.tmdbId in localCollection) continue
      catalog.ensureEpisodes(show.tmdbId)

      val addedAt = show.addedAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis()
      val updatedAt = show.updatedAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis()
      val myShows = MyShow.fromTmdbId(
        tmdbId = show.tmdbId,
        createdAt = addedAt,
        updatedAt = addedAt,
        watchedAt = updatedAt,
      )

      localSource.myShows.insert(listOf(myShows))
      Timber.d("Added to My Shows ${show.tmdbId} ...")
    }
  }

  private suspend fun importWatchlistShows(
    backupShows: BackupShows,
    localCollection: List<Long>,
  ) {
    for (show in backupShows.collectionWatchlist) {
      Timber.d("Importing show ${show.tmdbId} ...")
      statusListener?.invoke(Importing(show.title))

      if (localCollection.contains(show.tmdbId)) {
        Timber.d("Show already in collection. Skipping.")
        continue
      }

      catalog.ensure(Mode.SHOWS, listOf(show.tmdbId))
      val timestamp = show.addedAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis()
      val watchlistShow = WatchlistShow.fromTmdbId(show.tmdbId, timestamp)
      localSource.watchlistShows.insert(watchlistShow)

      Timber.d("Added to Watchlist ${show.tmdbId} ...")
    }
  }

  private suspend fun importHiddenShows(
    backupShows: BackupShows,
    localCollection: List<Long>,
  ) {
    for (show in backupShows.collectionHidden) {
      Timber.d("Importing show ${show.tmdbId} ...")
      statusListener?.invoke(Importing(show.title))

      if (localCollection.contains(show.tmdbId)) {
        Timber.d("Show already in collection. Skipping.")
        continue
      }

      catalog.ensure(Mode.SHOWS, listOf(show.tmdbId))
      val timestamp = show.addedAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis()
      val hiddenShow = ArchiveShow.fromTmdbId(show.tmdbId, timestamp)
      localSource.archiveShows.insert(hiddenShow)

      Timber.d("Added to Hidden ${show.tmdbId} ...")
    }
  }

  private suspend fun importShowsPinned(backup: BackupShows) {
    withContext(dispatchers.IO) {
      val localPinned = pinnedItemsRepository.getAllShows()
      for (pinned in backup.progressPinned) {
        if (!localPinned.contains(pinned)) {
          pinnedItemsRepository.addShowPinnedItem(IdTmdb(pinned))
        }
      }
    }
  }

  private suspend fun importShowsOnHold(backup: BackupShows) {
    withContext(dispatchers.IO) {
      val localOnHold = onHoldItemsRepository.getAll().map { it.id }
      for (onHoldShow in backup.progressOnHold) {
        if (!localOnHold.contains(onHoldShow)) {
          onHoldItemsRepository.addItem(IdTmdb(onHoldShow))
        }
      }
    }
  }

  private suspend fun importShowsRatings(backup: BackupShows) {
    withContext(dispatchers.IO) {
      val localRatings = ratingsRepository.loadShowsRatings()

      for (rating in backup.ratingsShows) {
        if (localRatings.any { it.idTmdb.id == rating.tmdbId }) {
          continue
        }

        val entity = Rating(
          idTmdb = rating.tmdbId,
          type = "show",
          rating = rating.rating,
          seasonNumber = null,
          episodeNumber = null,
          ratedAt = rating.ratedAt.toUtcDateTime() ?: nowUtc(),
          createdAt = nowUtc(),
          updatedAt = nowUtc(),
        )

        localSource.ratings.replace(entity)
      }
    }
  }

  private suspend fun importSeasonsRatings(backup: BackupShows) {
    withContext(dispatchers.IO) {
      val localRatings = ratingsRepository.loadSeasonsRatings()

      for (rating in backup.ratingsSeasons) {
        if (localRatings.any { it.idTmdb == rating.tmdbId }) {
          continue
        }

        val entity = Rating(
          idTmdb = rating.tmdbId,
          type = "season",
          idShowTmdb = rating.showTmdbId.takeIf { it > 0 },
          rating = rating.rating,
          seasonNumber = rating.seasonNumber,
          episodeNumber = null,
          ratedAt = rating.ratedAt.toUtcDateTime() ?: nowUtc(),
          createdAt = nowUtc(),
          updatedAt = nowUtc(),
        )

        localSource.ratings.replace(entity)
      }
    }
  }

  private suspend fun importEpisodesRatings(backup: BackupShows) {
    withContext(dispatchers.IO) {
      val localRatings = ratingsRepository.loadEpisodesRatings()

      for (rating in backup.ratingsEpisodes) {
        if (localRatings.any { it.idTmdb == rating.tmdbId }) {
          continue
        }

        val entity = Rating(
          idTmdb = rating.tmdbId,
          type = "episode",
          idShowTmdb = rating.showTmdbId.takeIf { it > 0 },
          rating = rating.rating,
          seasonNumber = rating.seasonNumber,
          episodeNumber = rating.episodeNumber,
          ratedAt = rating.ratedAt.toUtcDateTime() ?: nowUtc(),
          createdAt = nowUtc(),
          updatedAt = nowUtc(),
        )

        localSource.ratings.replace(entity)
      }
    }
  }
}
