package com.michaldrabik.repository

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcZone
import com.michaldrabik.data_local.database.model.EpisodesSyncLog
import com.michaldrabik.data_local.sources.EpisodesLocalDataSource
import com.michaldrabik.data_local.sources.EpisodesSyncLogLocalDataSource
import com.michaldrabik.data_local.sources.SeasonsLocalDataSource
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.EpisodeBundle
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Season
import com.michaldrabik.ui_model.SeasonBundle
import com.michaldrabik.ui_model.Show
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import com.michaldrabik.data_local.database.model.Episode as EpisodeDb

@Singleton
class EpisodesManager @Inject constructor(
  private val showsRepository: ShowsRepository,
  private val episodesLocalSource: EpisodesLocalDataSource,
  private val seasonsLocalSource: SeasonsLocalDataSource,
  private val syncLogLocalSource: EpisodesSyncLogLocalDataSource,
  private val transactions: TransactionsProvider,
  private val mappers: Mappers,
) {

  suspend fun getWatchedSeasonsIds(show: Show) = seasonsLocalSource.getAllWatchedIdsForShows(listOf(show.tmdbId))

  suspend fun getWatchedEpisodesIds(show: Show) = episodesLocalSource.getAllWatchedIdsForShows(listOf(show.tmdbId))

  suspend fun setSeasonWatched(
    seasonBundle: SeasonBundle,
    customDate: ZonedDateTime?,
  ): List<Episode> {
    val date = customDate?.toUtcZone() ?: nowUtc()
    val toAdd = mutableListOf<EpisodeDb>()
    transactions.withTransaction {
      val (season, show) = seasonBundle

      val dbSeason = mappers.season.toDatabase(season, show.ids.tmdb, true)
      val localSeason = seasonsLocalSource.getById(season.ids.tmdb.id)
      if (localSeason == null) {
        seasonsLocalSource.upsert(listOf(dbSeason))
      }

      val watchedIds = episodesLocalSource
        .getAllForSeason(season.ids.tmdb.id)
        .filter { it.isWatched }
        .map { it.idTmdb }
        .toSet()
      season.episodes.forEach { ep ->
        if (ep.ids.tmdb.id !in watchedIds) {
          val dbEpisode = mappers.episode.toDatabase(ep, season, show.ids.tmdb, true, date)
          toAdd.add(dbEpisode)
        }
      }

      if (toAdd.isNotEmpty()) {
        episodesLocalSource.upsertChunked(toAdd)
        startWatching(show.ids.tmdb)
      }
      seasonsLocalSource.update(listOf(dbSeason))
    }
    return toAdd.map { mappers.episode.fromDatabase(it) }
  }

  suspend fun setSeasonUnwatched(seasonBundle: SeasonBundle) {
    transactions.withTransaction {
      val (season, show) = seasonBundle

      val dbSeason = mappers.season.toDatabase(season, show.ids.tmdb, false)
      val watchedEpisodes = episodesLocalSource.getAllForSeason(season.ids.tmdb.id).filter { it.isWatched }
      val toSet = watchedEpisodes.map { it.copy(isWatched = false, lastWatchedAt = null) }

      val isShowFollowed = showsRepository.myShows.load(show.ids.tmdb) != null

      when {
        isShowFollowed -> {
          episodesLocalSource.upsertChunked(toSet)
          seasonsLocalSource.update(listOf(dbSeason))
        }
        else -> {
          episodesLocalSource.delete(toSet)
          seasonsLocalSource.delete(listOf(dbSeason))
        }
      }
      updateLastWatchTime(show.tmdbId, watchedEpisodes)
    }
  }

  suspend fun setEpisodeWatched(
    episodeId: Long,
    seasonId: Long,
    showId: IdTmdb,
  ): Boolean =
    transactions.withTransaction {
      val episode = episodesLocalSource.getById(showId.id, episodeId) ?: return@withTransaction false
      if (episode.idSeason != seasonId || episode.isWatched) return@withTransaction false
      val season = seasonsLocalSource.getById(seasonId) ?: return@withTransaction false
      val show = showsRepository.myShows.load(showId) ?: return@withTransaction false
      setEpisodeWatched(
        episodeBundle = EpisodeBundle(
          episode = mappers.episode.fromDatabase(episode),
          season = mappers.season.fromDatabase(season),
          show = show,
        ),
        customDate = null,
      )
      true
    }

  suspend fun setEpisodeWatched(
    episodeBundle: EpisodeBundle,
    customDate: ZonedDateTime?,
  ) {
    transactions.withTransaction {
      val (episode, season, show) = episodeBundle
      val date = customDate?.toUtcZone() ?: nowUtc()

      val dbEpisode = mappers.episode.toDatabase(episode, season, show.ids.tmdb, true, date)
      val dbSeason = mappers.season.toDatabase(season, show.ids.tmdb, false)

      val localSeason = seasonsLocalSource.getById(season.ids.tmdb.id)
      if (localSeason == null) {
        seasonsLocalSource.upsert(listOf(dbSeason))
      }
      episodesLocalSource.upsert(listOf(dbEpisode))
      onEpisodeSet(season, show)
      startWatching(show.ids.tmdb)
    }
  }

  suspend fun setEpisodeUnwatched(episodeBundle: EpisodeBundle) {
    transactions.withTransaction {
      val (episode, season, show) = episodeBundle

      val isShowFollowed = showsRepository.myShows.load(show.ids.tmdb) != null
      val dbEpisode = mappers.episode.toDatabase(episode, season, show.ids.tmdb, true, episode.lastWatchedAt)

      when {
        isShowFollowed -> {
          val ep = dbEpisode.copy(
            isWatched = false,
            lastWatchedAt = null,
          )
          episodesLocalSource.upsert(listOf(ep))
        }
        else -> {
          episodesLocalSource.delete(listOf(dbEpisode))
        }
      }

      onEpisodeSet(season, show)
      updateLastWatchTime(show.tmdbId, listOf(dbEpisode))
    }
  }

  suspend fun clearWatched(
    showId: IdTmdb,
    ids: Set<Long>? = null,
  ) {
    transactions.withTransaction {
      val watched = episodesLocalSource.getAllWatchedForShows(listOf(showId.id))
      val removed = watched.filter { ids == null || it.idTmdb in ids }
      val seasons = removed.map { it.idSeason }.toSet()
      episodesLocalSource.upsertChunked(removed.map { it.copy(isWatched = false, lastWatchedAt = null) })
      seasonsLocalSource.update(
        seasonsLocalSource
          .getAllByShowId(showId.id)
          .filter { it.idTmdb in seasons }
          .map { it.copy(isWatched = false) },
      )
      updateLastWatchTime(showId.id, removed)
    }
  }

  suspend fun mergeWatchedEpisodes(
    showId: Long,
    dates: Map<Long, ZonedDateTime?>,
    previous: Map<Long, Long>? = null,
  ): List<Long> =
    transactions.withTransaction {
      val episodes = episodesLocalSource.getAllByShowId(showId)
      check(episodes.map { it.idTmdb }.toSet().containsAll(dates.keys)) { "Missing TMDB episode" }
      val changed = episodes.mapNotNull { episode ->
        val id = episode.idTmdb
        val incoming = dates[id]
        val date = episode.lastWatchedAt?.toMillis()
        val unchanged = date != null && previous?.get(id) == date
        when {
          id !in dates && unchanged -> episode.copy(isWatched = false, lastWatchedAt = null)
          id !in dates -> null
          incoming != null && previous?.get(id) == incoming.toMillis() -> null
          !episode.isWatched -> episode.copy(isWatched = true, lastWatchedAt = incoming)
          previous != null &&
            incoming != null &&
            (date == null || date < incoming.toMillis() || unchanged) &&
            date != incoming.toMillis() -> episode.copy(lastWatchedAt = incoming)
          else -> null
        }
      }
      episodesLocalSource.upsertChunked(changed)
      val watched = episodesLocalSource.getAllWatchedForShows(listOf(showId))
      val bySeason = watched.groupingBy { it.idSeason }.eachCount()
      val seasons = seasonsLocalSource.getAllByShowId(showId)
      seasonsLocalSource.update(
        seasons.mapNotNull { season ->
          val complete = bySeason[season.idTmdb] == season.episodesCount
          if (complete != season.isWatched) season.copy(isWatched = complete) else null
        },
      )
      val last = watched.maxOfOrNull { it.lastWatchedAt?.toMillis() ?: 0L }
      if (previous != null && changed.any { it.isWatched } && last != null) {
        startWatching(IdTmdb(showId), last)
      } else {
        showsRepository.myShows.updateWatchedAt(showId, last ?: 0L)
      }
      val unwatched = episodes.filter { !it.isWatched }.map { it.idTmdb }.toSet()
      changed.filter { it.isWatched && it.idTmdb in unwatched }.map { it.idTmdb }
    }

  suspend fun invalidateSeasons(
    show: Show,
    remoteSeasons: List<Season>,
  ) {
    if (remoteSeasons.isEmpty()) return
    transactions.withTransaction {
      val watched = episodesLocalSource.getAllWatchedForShows(listOf(show.tmdbId)).associateBy { it.idTmdb }
      val seasons = remoteSeasons.map { season ->
        val completed = season.episodes.isNotEmpty() && season.episodes.all { it.ids.tmdb.id in watched }
        mappers.season.toDatabase(season, show.ids.tmdb, completed)
      }
      val episodes = remoteSeasons.flatMap { season ->
        season.episodes.map { episode ->
          val previous = watched[episode.ids.tmdb.id]
          mappers.episode.toDatabase(episode, season, show.ids.tmdb, previous != null, previous?.lastWatchedAt)
        }
      }
      val retained = seasons.map { it.idTmdb }.toSet() + watched.values.map { it.idSeason }
      val removed = seasonsLocalSource.getAllByShowId(show.tmdbId).filter { it.idTmdb !in retained }
      episodesLocalSource.deleteAllUnwatchedForShow(show.tmdbId)
      seasonsLocalSource.delete(removed)
      seasonsLocalSource.upsert(seasons)
      episodesLocalSource.upsertChunked(episodes)
      syncLogLocalSource.upsert(EpisodesSyncLog(show.tmdbId, nowUtcMillis()))
    }
  }

  private suspend fun onEpisodeSet(
    season: Season,
    show: Show,
  ) {
    val localEpisodes = episodesLocalSource.getAllForSeason(season.ids.tmdb.id)
    val isWatched = localEpisodes.count { it.isWatched } == season.episodeCount
    val dbSeason = mappers.season.toDatabase(season, show.ids.tmdb, isWatched)
    seasonsLocalSource.update(listOf(dbSeason))
  }

  private suspend fun startWatching(
    id: IdTmdb,
    importedLastWatch: Long? = null,
  ) {
    val saved = showsRepository.watchlistShows.exists(id)
    if (saved) showsRepository.watchlistShows.delete(id)
    val last = importedLastWatch ?: episodesLocalSource.getLatestWatchTime(id.id) ?: 0L
    val track = saved || importedLastWatch != null
    if (track && !showsRepository.myShows.exists(id) && !showsRepository.hiddenShows.exists(id)) {
      val addedAt = importedLastWatch?.let { episodesLocalSource.getFirstWatchTime(id.id) }
      showsRepository.myShows.insert(id, last, addedAt = addedAt)
    } else {
      showsRepository.myShows.updateWatchedAt(id.id, last)
    }
  }

  private suspend fun updateLastWatchTime(
    showId: Long,
    removed: List<EpisodeDb>,
  ) {
    val last = episodesLocalSource.getLatestWatchTime(showId)
    if (removed.isNotEmpty()) {
      val firstRemoved = removed.mapNotNull { it.lastWatchedAt?.toMillis() }.minOrNull()
      episodesLocalSource.forgetFirstWatch(showId, firstRemoved.takeIf { last != null })
    }
    showsRepository.myShows.updateWatchedAt(showId, last ?: 0L)
  }
}
