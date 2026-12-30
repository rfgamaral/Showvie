package com.michaldrabik.data_remote.tmdb

import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.data_remote.tmdb.model.TmdbSeason
import com.michaldrabik.data_remote.tmdb.model.TmdbEpisode
import com.michaldrabik.data_remote.tmdb.model.TmdbCollection
import com.michaldrabik.data_remote.tmdb.model.TmdbFindResult
import com.michaldrabik.data_remote.tmdb.model.TmdbImage
import com.michaldrabik.data_remote.tmdb.model.TmdbImages
import com.michaldrabik.data_remote.tmdb.model.TmdbPerson
import com.michaldrabik.data_remote.tmdb.model.TmdbStreamingCountry
import com.michaldrabik.data_remote.tmdb.model.TmdbTranslation

/**
 * Fetch/post remote resources via TMDB API
 */
interface TmdbRemoteDataSource {

  suspend fun fetchShow(tmdbId: Long): TmdbTitle

  suspend fun fetchMovie(tmdbId: Long): TmdbTitle

  suspend fun fetchSeasons(showTmdbId: Long): List<TmdbSeason>

  suspend fun fetchEpisodeIds(
    showTmdbId: Long,
    seasonNumber: Int,
    episodeNumber: Int,
  ): TmdbTitle.ExternalIds

  suspend fun fetchNextEpisode(showTmdbId: Long): TmdbEpisode?

  suspend fun fetchSeasonTranslations(
    showTmdbId: Long,
    seasonNumber: Int,
    code: String,
  ): List<TmdbEpisode>

  suspend fun fetchTranslation(
    type: String,
    tmdbId: Long,
    language: String,
  ): TmdbTranslation?

  suspend fun fetchSearch(
    query: String,
    withMovies: Boolean,
    withShows: Boolean = true,
  ): List<TmdbTitle>

  suspend fun findByImdbId(imdbId: String): TmdbFindResult

  suspend fun fetchDiscover(
    type: String,
    filters: Map<String, String>,
    limit: Int,
  ): List<TmdbTitle>

  suspend fun fetchRelated(
    type: String,
    tmdbId: Long,
    limit: Int,
  ): List<TmdbTitle>

  suspend fun fetchPersonCredits(
    tmdbId: Long,
    type: TmdbPerson.Type,
  ): List<TmdbTitle>

  suspend fun fetchMovieCollection(
    movieId: Long,
    language: String,
  ): TmdbCollection?

  suspend fun fetchMovieCollectionItems(collectionId: Long): List<TmdbTitle>

  suspend fun fetchShowImages(tmdbId: Long): TmdbImages?

  suspend fun fetchEpisodeImage(
    showTmdbId: Long?,
    season: Int?,
    episode: Int?,
  ): TmdbImage?

  suspend fun fetchMovieImages(tmdbId: Long): TmdbImages?

  suspend fun fetchMoviePeople(tmdbId: Long): Map<TmdbPerson.Type, List<TmdbPerson>>

  suspend fun fetchShowPeople(tmdbId: Long): Map<TmdbPerson.Type, List<TmdbPerson>>

  suspend fun fetchShowWatchProviders(
    tmdbId: Long,
    countryCode: String,
  ): TmdbStreamingCountry?

  suspend fun fetchMovieWatchProviders(
    tmdbId: Long,
    countryCode: String,
  ): TmdbStreamingCountry?

  suspend fun fetchPersonDetails(id: Long): TmdbPerson

  suspend fun fetchPersonTranslations(id: Long): Map<String, TmdbTranslation.Data>

  suspend fun fetchPersonImages(tmdbId: Long): TmdbImages
}
