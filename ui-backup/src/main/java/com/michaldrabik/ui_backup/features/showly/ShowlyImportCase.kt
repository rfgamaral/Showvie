package com.michaldrabik.ui_backup.features.showly

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.ArchiveMovie
import com.michaldrabik.data_local.database.model.ArchiveShow
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.database.model.MyMovie
import com.michaldrabik.data_local.database.model.MyShow
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.data_local.database.model.WatchlistMovie
import com.michaldrabik.data_local.database.model.WatchlistShow
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.ui_backup.features.import_.runners.BackupImportListsRunner
import com.michaldrabik.ui_backup.model.showly.ShowlyBackup.Title
import com.michaldrabik.ui_base.mdblist.MdbListAccount
import com.michaldrabik.ui_model.IdTmdb
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

internal class ShowlyImportCase @Inject constructor(
  private val local: LocalDataSource,
  private val pins: PinnedItemsRepository,
  private val holds: OnHoldItemsRepository,
  private val transactions: TransactionsProvider,
  private val account: MdbListAccount,
  private val catalog: ShowlyImportCatalog,
  private val episodes: EpisodesManager,
  private val lists: BackupImportListsRunner,
) {

  suspend fun preview(plan: ShowlyImportPlan) = transactions.withTransaction { missing(plan) }

  suspend fun apply(
    plan: ShowlyImportPlan,
    progress: (Int, Int) -> Unit,
  ): ShowlyImportPlan {
    val verified = catalog.verify(plan, progress)
    return account.syncLock.withLock {
      val result = transactions.withTransaction {
        val additions = missing(verified)
        save(additions)
        additions
      }
      result.pinnedShows.forEach { pins.addShowPinnedItem(IdTmdb(it)) }
      result.pinnedMovies.forEach { pins.addMoviePinnedItem(IdTmdb(it)) }
      result.onHold.forEach { holds.addItem(IdTmdb(it)) }
      result
    }
  }

  private suspend fun missing(plan: ShowlyImportPlan): ShowlyImportPlan {
    val pending = local.mdbListSyncQueue.getAll().filter { it.remove }

    fun removals(type: Type) = pending.filter { it.type == type }.map { it.idTmdb }.toSet()

    val tracked = local.myShows.getAllTmdbIds().toSet()
    val saved = local.watchlistShows.getAllTmdbIds().toSet()
    val hidden = local.archiveShows.getAllTmdbIds().toSet()
    val knownMovies = local.myMovies.getAllTmdbIds().toMutableSet()
    val savedMovies = local.watchlistMovies.getAllTmdbIds().toSet()
    knownMovies +=
      savedMovies + local.archiveMovies.getAllTmdbIds() + removals(Type.MOVIE) + removals(Type.MOVIE_WATCHLIST)

    val shows = plan.shows.distinctBy { it.tmdbId }.filterNot { it.tmdbId in tracked || it.tmdbId in hidden }
    val active = tracked + shows.map { it.tmdbId }
    val watchlist = saved + hidden + removals(Type.SHOW_WATCHLIST)
    val savedShows = plan.savedShows.distinctBy { it.tmdbId }.filterNot { it.tmdbId in watchlist }
    val busy = active + watchlist + savedShows.map { it.tmdbId } + removals(Type.DROPPED)
    val movies = plan.movies.filter { knownMovies.add(it.tmdbId) }
    val newSavedMovies = plan.savedMovies.filter { knownMovies.add(it.tmdbId) }
    val pinnableMovies = savedMovies + newSavedMovies.map { it.tmdbId }

    val watched = plan.episodes
      .map { it.showTmdbId }
      .distinct()
      .chunked(500)
      .flatMap { local.episodes.getAllWatchedIdsForShows(it) }
      .toMutableSet()
    watched += removals(Type.EPISODE)
    val ratings = local.ratings.getAll()
    val rated = ratings.map { it.type to it.idTmdb }.toMutableSet()
    rated += pending.mapNotNull { item -> item.type.ratingType?.let { it to item.idTmdb } }
    val ratedSeasons = ratings.filter { it.type == "season" }.map { it.idShowTmdb to it.seasonNumber }.toMutableSet()
    val listNames = local.customLists
      .getAll()
      .map { it.name.trim().lowercase() }
      .toMutableSet()
    val pinned = pins.getAllShows().toSet()
    val held = holds.getAll().map { it.id }.toSet() + removals(Type.DROPPED)
    val newHolds = plan.onHold.distinct().filter { it in active && it !in held && it !in pinned }
    val moviePins = pins.getAllMovies().toSet()
    val result = plan.copy(
      shows = shows,
      savedShows = savedShows,
      hiddenShows = plan.hiddenShows.distinctBy { it.tmdbId }.filterNot { it.tmdbId in busy },
      movies = movies,
      savedMovies = newSavedMovies,
      hiddenMovies = plan.hiddenMovies.filter { knownMovies.add(it.tmdbId) },
      episodes = plan.episodes.filter { watched.add(it.tmdbId) },
      ratings = plan.ratings.filter {
        if (it.tmdbId == null) ratedSeasons.add(it.showId to it.season) else rated.add(it.type to it.tmdbId)
      },
      pinnedShows = plan.pinnedShows.distinct().filter {
        it in active && it !in pinned && it !in held && it !in newHolds
      },
      onHold = newHolds,
      pinnedMovies = plan.pinnedMovies.distinct().filter { it in pinnableMovies && it !in moviePins },
      lists = plan.lists.filter { listNames.add(it.name.trim().lowercase()) },
    )
    return result.copy(existing = plan.existing + plan.count - result.count)
  }

  private suspend fun save(plan: ShowlyImportPlan) {
    fun Title.date() = requireNotNull(addedAt.toUtcDateTime()).toMillis()

    val shows = plan.shows.map {
      val added = it.date()
      val lastWatch = local.episodes.getLatestWatchTime(it.tmdbId) ?: 0L
      MyShow.fromTmdbId(it.tmdbId, added, it.updatedAt.toUtcDateTime()?.toMillis() ?: added, lastWatch)
    }
    local.myShows.insert(shows)
    plan.savedShows.forEach { local.watchlistShows.insert(WatchlistShow.fromTmdbId(it.tmdbId, it.date())) }
    plan.hiddenShows.forEach { local.archiveShows.insert(ArchiveShow.fromTmdbId(it.tmdbId, it.date())) }
    for ((id, watches) in plan.episodes.groupBy { it.showTmdbId }) {
      episodes.mergeWatchedEpisodes(id, watches.associate { it.tmdbId to it.addedAt.toUtcDateTime() })
    }

    val movies = plan.movies.map {
      val watched = it.date()
      MyMovie.fromTmdbId(it.tmdbId, watched, watched)
    }
    local.myMovies.insert(movies)
    plan.savedMovies.forEach { local.watchlistMovies.insert(WatchlistMovie.fromTmdbId(it.tmdbId, it.date())) }
    plan.hiddenMovies.forEach { local.archiveMovies.insert(ArchiveMovie.fromTmdbId(it.tmdbId, it.date())) }
    val now = nowUtc()
    for (score in plan.ratings) {
      local.ratings.replace(
        Rating(
          idTmdb = requireNotNull(score.tmdbId),
          type = score.type,
          rating = score.rating.toFloat(),
          ratedAt = score.ratedAt,
          seasonNumber = score.season,
          episodeNumber = score.episode,
          idShowTmdb = score.showId,
          createdAt = now,
          updatedAt = now,
        ),
      )
    }
    plan.lists.forEach { lists.importList(it) }
  }
}
