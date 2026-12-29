package com.michaldrabik.repository

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.repository.images.MovieImagesProvider
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.settings.SettingsRatingsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageStatus
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.RatingType.EPISODE
import com.michaldrabik.ui_model.RatingType.MOVIE
import com.michaldrabik.ui_model.RatingType.SEASON
import com.michaldrabik.ui_model.RatingType.SHOW
import com.michaldrabik.ui_model.ShowStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import com.michaldrabik.data_local.database.model.Episode as EpisodeDb

@Singleton
class RatingPromptsRepository @Inject constructor(
  private val local: LocalDataSource,
  private val ratingsSettings: SettingsRatingsRepository,
  private val settings: SettingsRepository,
  private val translations: TranslationsRepository,
  private val showImages: ShowImagesProvider,
  private val movieImages: MovieImagesProvider,
  private val mappers: Mappers,
) {

  companion object {
    private const val WATCHED = "remind:watched:"
    private const val IMPORTED = "remind:imported:"
    private const val DISMISSED = "remind:dismissed:"
    private const val POSTER_TIMEOUT_MS = 1500L
    private const val QUERY_LIMIT = 500
    private val MAX_AGE_MS = TimeUnit.DAYS.toMillis(7)
  }

  val remindersEnabled get() = ratingsSettings.reminders.isNotEmpty()

  suspend fun loadQuickRatings(
    type: RatingType,
    ids: List<Long>,
  ): List<RatingPrompt> {
    val types = ratingsSettings.quickRatings
    if (types.isEmpty()) return emptyList()
    val watched = find(if (type == MOVIE) MOVIE else EPISODE, ids)
    val candidates = if (type == SEASON) findCompleted(watched) else watched + findCompleted(watched)
    return createPrompts(candidates.filter { it.type in types })
  }

  suspend fun loadReminders(onReady: (List<RatingPrompt>) -> Unit = {}): List<RatingPrompt> {
    val candidates = ratingsSettings.reminders.flatMap { type ->
      val dismissed = local.mdbListSyncLog
        .get(DISMISSED + type.name)
        .map { it.id }
        .toSet()
      val watched = local.mdbListSyncLog
        .get(WATCHED + type.name)
        .filter { it.version >= oldestWatch() && it.id !in dismissed }
        .associate { it.id to it.version }
      find(type, watched.keys).map { it.copy(watchedAt = watched.getValue(it.id)) }
    }
    return createPrompts(candidates, onReady)
  }

  suspend fun addReminders(
    type: RatingType,
    watched: Map<Long, Long>,
  ) = saveWatched(WATCHED, type, watched)

  suspend fun holdImported(
    type: RatingType,
    watched: Map<Long, Long>,
  ) = saveWatched(IMPORTED, type, watched)

  suspend fun releaseImported() {
    for (type in RatingType.entries) {
      val imported = local.mdbListSyncLog.get(IMPORTED + type.name)
      save(WATCHED + type.name, imported.associate { it.id to it.version })
      forget(IMPORTED + type.name, imported.map { it.id })
    }
  }

  suspend fun dismiss(prompts: List<RatingPrompt>) {
    val now = nowUtcMillis()
    local.mdbListSyncLog.record(prompts.map { MdbListSyncLog(DISMISSED + it.type.name, it.id.id, now) })
  }

  suspend fun undoDismiss(prompts: List<RatingPrompt>) {
    prompts.groupBy { it.type }.forEach { (type, items) ->
      forget(DISMISSED + type.name, items.map { it.id.id })
    }
  }

  private suspend fun saveWatched(
    bucket: String,
    type: RatingType,
    watched: Map<Long, Long>,
  ) {
    val recent = watched.filterValues { it >= oldestWatch() }
    save(bucket + type.name, recent)
    if (type != EPISODE) return
    for ((completedType, items) in findCompleted(find(EPISODE, recent.keys)).groupBy { it.type }) {
      save(bucket + completedType.name, items.associate { it.id to it.watchedAt })
    }
  }

  private suspend fun save(
    bucket: String,
    watched: Map<Long, Long>,
  ) {
    if (watched.isEmpty()) return
    val expired = local.mdbListSyncLog.get(bucket).filter { it.version < oldestWatch() }
    forget(bucket, expired.map { it.id })
    local.mdbListSyncLog.record(watched.map { (id, date) -> MdbListSyncLog(bucket, id, date) })
  }

  private suspend fun forget(
    bucket: String,
    ids: List<Long>,
  ) = ids.chunked(QUERY_LIMIT).forEach { local.mdbListSyncLog.forget(bucket, it) }

  private suspend fun find(
    type: RatingType,
    ids: Collection<Long>,
  ): List<Candidate> =
    ids.chunked(QUERY_LIMIT).flatMap { chunk ->
      when (type) {
        MOVIE ->
          local.myMovies
            .getAll(chunk)
            .filter { it.createdAt >= oldestWatch() }
            .map { Candidate(MOVIE, it.idTmdb, it.idTmdb, it.createdAt) }
        EPISODE ->
          local.episodes
            .getAll(chunk)
            .filter { it.isWatched && it.isRecent() }
            .map { Candidate(EPISODE, it.idTmdb, it.idShowTmdb, it.watchedAt(), it.seasonNumber, it) }
        SEASON ->
          local.seasons
            .getAll(chunk)
            .filter { it.isWatched }
            .filter { season -> local.episodes.getAllForSeason(season.idTmdb).any { it.isRecent() } }
            .map { Candidate(SEASON, it.idTmdb, it.idShowTmdb, 0L, it.seasonNumber) }
        SHOW -> chunk.filter { isFinished(it) }.map { Candidate(SHOW, it, it, 0L) }
      }
    }

  private suspend fun findCompleted(watched: List<Candidate>): List<Candidate> {
    val episodes = watched.mapNotNull { it.episode }.filter { it.seasonNumber > 0 }
    val seasons = episodes.groupBy { it.idSeason }.mapValues { (_, items) -> items.maxOf { it.watchedAt() } }
    val shows = episodes.groupBy { it.idShowTmdb }.mapValues { (_, items) -> items.maxOf { it.watchedAt() } }
    return find(SEASON, seasons.keys).map { it.copy(watchedAt = seasons.getValue(it.id)) } +
      find(SHOW, shows.keys).map { it.copy(watchedAt = shows.getValue(it.id)) }
  }

  private suspend fun isFinished(showId: Long): Boolean {
    val show = local.shows.getById(showId) ?: return false
    if (show.status != ShowStatus.ENDED.key && show.status != ShowStatus.CANCELED.key) return false

    val episodes = local.episodes.getAllByShowId(showId).filter { it.seasonNumber > 0 }
    if (episodes.size < show.airedEpisodes || episodes.any { !it.isWatched }) return false
    if (episodes.none { it.isRecent() }) return false
    return local.seasons.getAllByShowId(showId).none { it.seasonNumber > 0 && it.episodesCount > 0 && !it.isWatched }
  }

  private suspend fun findUnrated(candidates: List<Candidate>) =
    candidates
      .filter { it.type != MOVIE || settings.isMoviesEnabled }
      .groupBy { it.type }
      .flatMap { (type, items) ->
        val rated = items
          .map { it.id }
          .chunked(QUERY_LIMIT)
          .flatMap { local.ratings.getAllByType(it, type.name.lowercase()) }
          .map { it.idTmdb }
          .toSet()
        items.filter { it.id !in rated }
      }.sortedWith(
        compareByDescending<Candidate> { it.watchedAt }
          .thenBy { it.type }
          .thenBy { it.seasonNumber }
          .thenBy { it.episode?.episodeNumber },
      )

  private suspend fun createPrompts(
    candidates: List<Candidate>,
    onReady: (List<RatingPrompt>) -> Unit = {},
  ): List<RatingPrompt> =
    coroutineScope {
      val unrated = findUnrated(candidates)
      if (unrated.isEmpty()) return@coroutineScope emptyList()
      val language = translations.getLanguage()
      val titles = unrated
        .map { (it.type == MOVIE) to it.titleId }
        .distinct()
        .map { key ->
          val (isMovie, id) = key
          async { key to if (isMovie) loadMovie(id, language) else loadShow(id, language) }
        }.awaitAll()
        .toMap()
      val prompts = unrated.mapNotNull { item ->
        val title = titles[(item.type == MOVIE) to item.titleId] ?: return@mapNotNull null
        RatingPrompt(
          type = item.type,
          id = IdTmdb(item.id),
          title = title.name,
          posterUrl = title.cachedPoster,
          showId = item.seasonNumber?.let { IdTmdb(item.titleId) },
          seasonNumber = item.seasonNumber,
          episodeNumber = item.episode?.episodeNumber,
          episodeTitle = item.episode?.let { loadEpisodeTitle(it, language) },
        )
      }
      if (prompts.none { it.posterUrl == null }) return@coroutineScope prompts
      onReady(prompts)
      val posters = titles.mapValues { (_, title) ->
        if (title == null || title.cachedPoster != null) null else async { loadPoster(title.loadPoster) }
      }
      prompts.map { prompt ->
        val key = (prompt.type == MOVIE) to (prompt.showId ?: prompt.id).id
        posters[key]?.await()?.let { prompt.copy(posterUrl = it) } ?: prompt
      }
    }

  private suspend fun loadShow(
    id: Long,
    language: String,
  ): Title? {
    val show = local.shows.getById(id)?.let { mappers.show.fromDatabase(it) } ?: return null
    val translation = translations.loadTranslation(show, language, onlyLocal = true)
    return Title(
      name = translation?.title?.takeIf { it.isNotBlank() } ?: show.title,
      cachedPoster = loadPoster { showImages.findCachedImage(show, ImageType.POSTER) },
      loadPoster = { showImages.loadRemoteImage(show, ImageType.POSTER) },
    )
  }

  private suspend fun loadMovie(
    id: Long,
    language: String,
  ): Title? {
    val movie = local.movies.getById(id)?.let { mappers.movie.fromDatabase(it) } ?: return null
    val translation = translations.loadTranslation(movie, language, onlyLocal = true)
    return Title(
      name = translation?.title?.takeIf { it.isNotBlank() } ?: movie.title,
      cachedPoster = loadPoster { movieImages.findCachedImage(movie, ImageType.POSTER) },
      loadPoster = { movieImages.loadRemoteImage(movie, ImageType.POSTER) },
    )
  }

  private suspend fun loadEpisodeTitle(
    item: EpisodeDb,
    language: String,
  ): String {
    val episode = mappers.episode.fromDatabase(item)
    val translation = translations.loadTranslation(episode, IdTmdb(item.idShowTmdb), language, onlyLocal = true)
    return translation?.title?.takeIf { it.isNotBlank() } ?: episode.title
  }

  private suspend fun loadPoster(load: suspend () -> Image): String? =
    withTimeoutOrNull(POSTER_TIMEOUT_MS) {
      try {
        load().takeIf { it.status == ImageStatus.AVAILABLE }?.fullFileUrl
      } catch (error: CancellationException) {
        throw error
      } catch (error: Throwable) {
        Timber.w(error)
        null
      }
    }

  private fun oldestWatch() = nowUtcMillis() - MAX_AGE_MS

  private fun EpisodeDb.watchedAt() = lastWatchedAt?.toMillis() ?: 0L

  private fun EpisodeDb.isRecent() = watchedAt() >= oldestWatch()

  private data class Candidate(
    val type: RatingType,
    val id: Long,
    val titleId: Long,
    val watchedAt: Long,
    val seasonNumber: Int? = null,
    val episode: EpisodeDb? = null,
  )

  private data class Title(
    val name: String,
    val cachedPoster: String?,
    val loadPoster: suspend () -> Image,
  )
}
