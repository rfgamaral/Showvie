package com.michaldrabik.data_remote.tmdb.api

import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.data_remote.tmdb.model.TmdbSeason
import com.michaldrabik.data_remote.tmdb.model.TmdbCollection
import com.michaldrabik.data_remote.tmdb.model.TmdbFindResult
import com.michaldrabik.data_remote.tmdb.model.TmdbCredits
import com.michaldrabik.data_remote.tmdb.model.TmdbPage
import retrofit2.http.Query
import retrofit2.http.QueryMap
import com.michaldrabik.data_remote.tmdb.model.TmdbImages
import com.michaldrabik.data_remote.tmdb.model.TmdbPeople
import com.michaldrabik.data_remote.tmdb.model.TmdbPerson
import com.michaldrabik.data_remote.tmdb.model.TmdbStreamings
import com.michaldrabik.data_remote.tmdb.model.TmdbTranslationResponse
import retrofit2.http.GET
import retrofit2.http.Path

interface TmdbService {

  @GET("tv/{id}")
  suspend fun show(
    @Path("id") id: Long,
    @Query("append_to_response") append: String? = null,
  ): TmdbTitle

  @GET("movie/{id}")
  suspend fun movie(
    @Path("id") id: Long,
    @Query("append_to_response") append: String? = null,
  ): TmdbTitle

  @GET("tv/{id}/season/{season}")
  suspend fun season(
    @Path("id") id: Long,
    @Path("season") season: Int,
    @Query("language") language: String? = null,
  ): TmdbSeason

  @GET("tv/{id}/season/{season}/episode/{episode}/external_ids")
  suspend fun episodeIds(
    @Path("id") id: Long,
    @Path("season") season: Int,
    @Path("episode") episode: Int,
  ): TmdbTitle.ExternalIds

  @GET("search/{type}")
  suspend fun search(
    @Path("type") type: String,
    @Query("query") query: String,
    @Query("page") page: Int,
  ): TmdbPage

  @GET("find/{id}?external_source=imdb_id")
  suspend fun find(
    @Path("id") imdbId: String,
  ): TmdbFindResult

  @GET("trending/{type}/week")
  suspend fun trending(
    @Path("type") type: String,
    @Query("page") page: Int,
  ): TmdbPage

  @GET("discover/{type}")
  suspend fun discover(
    @Path("type") type: String,
    @QueryMap filters: Map<String, String>,
    @Query("page") page: Int,
  ): TmdbPage

  @GET("{type}/{id}/{category}")
  suspend fun related(
    @Path("type") type: String,
    @Path("id") id: Long,
    @Path("category") category: String,
    @Query("page") page: Int,
  ): TmdbPage

  @GET("collection/{id}")
  suspend fun collection(
    @Path("id") id: Long,
    @Query("language") language: String? = null,
  ): TmdbCollection

  @GET("person/{id}/combined_credits")
  suspend fun credits(
    @Path("id") id: Long,
  ): TmdbCredits

  @GET("{type}/{id}/translations")
  suspend fun translations(
    @Path("type") type: String,
    @Path("id") id: Long,
  ): TmdbTranslationResponse

  @GET("tv/{tmdbId}/images")
  suspend fun fetchShowImages(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbImages

  @GET("tv/{tmdbId}/season/{season}/episode/{episode}/images")
  suspend fun fetchEpisodeImages(
    @Path("tmdbId") tmdbId: Long?,
    @Path("season") seasonNumber: Int?,
    @Path("episode") episodeNumber: Int?,
  ): TmdbImages

  @GET("movie/{tmdbId}/images")
  suspend fun fetchMovieImages(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbImages

  @GET("person/{tmdbId}/images")
  suspend fun fetchPersonImages(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbImages

  @GET("person/{tmdbId}")
  suspend fun fetchPersonDetails(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbPerson

  @GET("person/{tmdbId}/translations")
  suspend fun fetchPersonTranslation(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbTranslationResponse

  @GET("movie/{tmdbId}/credits")
  suspend fun fetchMoviePeople(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbPeople

  @GET("tv/{tmdbId}/aggregate_credits")
  suspend fun fetchShowPeople(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbPeople

  @GET("movie/{tmdbId}/watch/providers")
  suspend fun fetchMovieWatchProviders(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbStreamings

  @GET("tv/{tmdbId}/watch/providers")
  suspend fun fetchShowWatchProviders(
    @Path("tmdbId") tmdbId: Long,
  ): TmdbStreamings
}
