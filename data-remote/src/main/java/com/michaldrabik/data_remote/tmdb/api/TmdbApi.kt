package com.michaldrabik.data_remote.tmdb.api

import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.data_remote.tmdb.model.TmdbPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.michaldrabik.data_remote.tmdb.TmdbRemoteDataSource
import com.michaldrabik.data_remote.tmdb.model.TmdbImages
import com.michaldrabik.data_remote.tmdb.model.TmdbPerson
import com.michaldrabik.data_remote.tmdb.model.TmdbStreamingCountry
import com.michaldrabik.data_remote.tmdb.model.TmdbTranslation
import retrofit2.HttpException

internal class TmdbApi(
  private val service: TmdbService,
) : TmdbRemoteDataSource {

  override suspend fun fetchShow(tmdbId: Long) =
    service.show(tmdbId, "external_ids,videos,keywords,content_ratings,season/1")

  override suspend fun fetchMovie(tmdbId: Long) = service.movie(tmdbId, "external_ids,videos,keywords")

  override suspend fun fetchSeasons(showTmdbId: Long) =
    coroutineScope {
      val seasons = checkNotNull(service.show(showTmdbId).seasons)
      seasons
        .sortedByDescending { it.season_number }
        .chunked(4)
        .flatMap { batch ->
          batch
            .map { season ->
              async {
                val result = service.season(showTmdbId, season.season_number)
                check(result.episodes != null)
                if (season.season_number < 2) return@async result
                val offset = seasons
                  .filter { it.season_number in 1 until season.season_number }
                  .sumOf { it.episode_count ?: 0 }
                result.copy(episodes = result.episodes.map { it.copy(absoluteNumber = offset + it.episode_number) })
              }
            }.awaitAll()
        }
    }

  override suspend fun fetchEpisodeIds(
    showTmdbId: Long,
    seasonNumber: Int,
    episodeNumber: Int,
  ) = service.episodeIds(showTmdbId, seasonNumber, episodeNumber)

  override suspend fun fetchNextEpisode(showTmdbId: Long) = service.show(showTmdbId).next_episode_to_air

  override suspend fun fetchSeasonTranslations(
    showTmdbId: Long,
    seasonNumber: Int,
    code: String,
  ) = service.season(showTmdbId, seasonNumber, code).episodes.orEmpty()

  override suspend fun fetchTranslation(
    type: String,
    tmdbId: Long,
    language: String,
  ): TmdbTranslation? {
    val country = when (language) {
      "zh" -> "CN"
      "fr" -> "FR"
      else -> null
    }
    return service
      .translations(type, tmdbId)
      .translations
      .orEmpty()
      .firstOrNull { it.language == language && (country == null || it.iso_3166_1 == country) }
  }

  override suspend fun fetchSearch(
    query: String,
    withMovies: Boolean,
    withShows: Boolean,
  ): List<TmdbTitle> {
    val type = when {
      !withShows -> "movie"
      !withMovies -> "tv"
      else -> "multi"
    }
    val titles = pages(50) { page -> service.search(type, query, page) }
    return when (type) {
      "movie" -> titles.map { it.copy(media_type = "movie") }
      "tv" -> titles
      else -> titles.filter { it.media_type == "tv" || it.media_type == "movie" }
    }
  }

  override suspend fun findByImdbId(imdbId: String) = service.find(imdbId)

  override suspend fun fetchDiscover(
    type: String,
    filters: Map<String, String>,
    limit: Int,
  ) = pages(limit) { page ->
    if (filters.isEmpty()) service.trending(type, page) else service.discover(type, filters, page)
  }

  override suspend fun fetchRelated(
    type: String,
    tmdbId: Long,
    limit: Int,
  ) = pages(limit) { service.related(type, tmdbId, "recommendations", it) }
    .ifEmpty { pages(limit) { service.related(type, tmdbId, "similar", it) } }

  private suspend fun pages(
    limit: Int,
    fetch: suspend (Int) -> TmdbPage,
  ): List<TmdbTitle> =
    coroutineScope {
      val first = fetch(1)
      val last = minOf(first.total_pages, (limit + 19) / 20, 500)
      val rest = (2..last).map { async { fetch(it).results } }.awaitAll()
      (first.results + rest.flatten()).distinctBy { it.media_type to it.id }.take(limit)
    }

  override suspend fun fetchPersonCredits(
    tmdbId: Long,
    type: TmdbPerson.Type,
  ): List<TmdbTitle> {
    val credits = service.credits(tmdbId)
    return (if (type == TmdbPerson.Type.CAST) credits.cast else credits.crew)
      .filter { it.media_type == "tv" || it.media_type == "movie" }
      .distinctBy { it.media_type to it.id }
  }

  override suspend fun fetchMovieCollection(
    movieId: Long,
    language: String,
  ) = service
    .movie(movieId)
    .belongs_to_collection
    ?.let { service.collection(it.id, language) }

  override suspend fun fetchMovieCollectionItems(collectionId: Long) =
    service
      .collection(collectionId)
      .parts
      .orEmpty()
      .sortedBy { it.release_date?.ifBlank { null } ?: "9999" }

  override suspend fun fetchShowImages(tmdbId: Long) = fetchTitleImages(tmdbId, service::fetchShowImages)

  override suspend fun fetchEpisodeImage(
    showTmdbId: Long?,
    season: Int?,
    episode: Int?,
  ) = try {
    if (showTmdbId == null || showTmdbId <= 0 || season == null || season < 0 || episode == null || episode <= 0) {
      null
    } else {
      service.fetchEpisodeImages(showTmdbId, season, episode).stills?.firstOrNull()
    }
  } catch (error: Throwable) {
    null
  }

  override suspend fun fetchMovieImages(tmdbId: Long) = fetchTitleImages(tmdbId, service::fetchMovieImages)

  override suspend fun fetchMoviePeople(tmdbId: Long): Map<TmdbPerson.Type, List<TmdbPerson>> {
    val result = service.fetchMoviePeople(tmdbId)
    val cast = result.cast?.toList() ?: emptyList()
    val crew = result.crew?.toList() ?: emptyList()
    return mapOf(
      TmdbPerson.Type.CAST to cast,
      TmdbPerson.Type.CREW to crew,
    )
  }

  override suspend fun fetchShowPeople(tmdbId: Long): Map<TmdbPerson.Type, List<TmdbPerson>> {
    val result = service.fetchShowPeople(tmdbId)
    val cast = result.cast?.toList() ?: emptyList()
    val crew = result.crew?.toList() ?: emptyList()
    return mapOf(
      TmdbPerson.Type.CAST to cast,
      TmdbPerson.Type.CREW to crew,
    )
  }

  override suspend fun fetchShowWatchProviders(
    tmdbId: Long,
    countryCode: String,
  ): TmdbStreamingCountry? {
    val result = service.fetchShowWatchProviders(tmdbId)
    val code = when (countryCode.uppercase()) {
      "UK" -> "GB"
      else -> countryCode.uppercase()
    }
    return result.results[code]
  }

  override suspend fun fetchMovieWatchProviders(
    tmdbId: Long,
    countryCode: String,
  ): TmdbStreamingCountry? {
    val result = service.fetchMovieWatchProviders(tmdbId)
    val code = when (countryCode.uppercase()) {
      "UK" -> "GB"
      else -> countryCode.uppercase()
    }
    return result.results[code]
  }

  override suspend fun fetchPersonDetails(id: Long): TmdbPerson = service.fetchPersonDetails(id)

  override suspend fun fetchPersonTranslations(id: Long): Map<String, TmdbTranslation.Data> {
    val result = service.fetchPersonTranslation(id).translations ?: emptyList()
    return result
      .filter {
        if (it.iso_639_1.lowercase() != "zh") true else it.iso_3166_1.lowercase() == "cn"
      } // Chinese Simplified filter
      .associateBy(
        keySelector = { it.language },
        valueTransform = { it.data ?: TmdbTranslation.Data(null) },
      )
  }

  override suspend fun fetchPersonImages(tmdbId: Long) =
    try {
      if (tmdbId <= 0) TmdbImages.EMPTY else service.fetchPersonImages(tmdbId)
    } catch (error: Throwable) {
      TmdbImages.EMPTY
    }

  private suspend fun fetchTitleImages(
    tmdbId: Long,
    fetch: suspend (Long) -> TmdbImages,
  ): TmdbImages? =
    try {
      if (tmdbId <= 0) TmdbImages.EMPTY else fetch(tmdbId)
    } catch (error: CancellationException) {
      throw error
    } catch (error: HttpException) {
      if (error.code() == 404) TmdbImages.EMPTY else null
    } catch (error: Throwable) {
      null
    }
}
