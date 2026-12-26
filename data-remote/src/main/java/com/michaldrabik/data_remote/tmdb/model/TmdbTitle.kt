package com.michaldrabik.data_remote.tmdb.model

import com.squareup.moshi.Json

data class TmdbTitle(
  val id: Long,
  val media_type: String? = null,
  val title: String? = null,
  val name: String? = null,
  val overview: String? = null,
  val first_air_date: String? = null,
  val release_date: String? = null,
  val vote_average: Float? = null,
  val vote_count: Long? = null,
  val original_language: String? = null,
  val origin_country: List<String>? = null,
  val keywords: Keywords? = null,
  val genre_ids: List<Int>? = null,
  val genres: List<Genre>? = null,
  val networks: List<Network>? = null,
  val runtime: Int? = null,
  val episode_run_time: List<Int>? = null,
  val status: String? = null,
  val homepage: String? = null,
  val external_ids: ExternalIds? = null,
  val content_ratings: Results<Certification>? = null,
  val videos: Results<Video>? = null,
  val belongs_to_collection: TmdbCollection? = null,
  val seasons: List<TmdbSeason>? = null,
  @Json(name = "season/1") val first_season: Episodes? = null,
  val last_episode_to_air: TmdbEpisode? = null,
  val next_episode_to_air: TmdbEpisode? = null,
) {

  data class Keywords(
    val results: List<Genre>?,
    val keywords: List<Genre>?,
  )

  data class Genre(
    val id: Int,
  )

  data class Network(
    val name: String,
  )

  data class ExternalIds(
    val imdb_id: String?,
    val tvdb_id: Long?,
  )

  data class Certification(
    val iso_3166_1: String,
    val rating: String?,
  )

  data class Video(
    val site: String,
    val type: String,
    val key: String,
  )

  data class Results<T>(
    val results: List<T>,
  )

  data class Episodes(
    val episodes: List<TmdbEpisode>?,
  )

  fun trailer(): String? =
    videos
      ?.results
      ?.firstOrNull { it.site == "YouTube" && it.type == "Trailer" }
      ?.let { "https://www.youtube.com/watch?v=${it.key}" }

  fun episodeRuntime(): Int {
    val runtimes = first_season
      ?.episodes
      .orEmpty()
      .mapNotNull { it.runtime }
      .filter { it > 0 }
      .sorted()
    return episode_run_time?.firstOrNull { it > 0 }
      ?: runtimes.getOrNull(runtimes.size / 2)
      ?: last_episode_to_air?.runtime
      ?: 0
  }

  fun airedEpisodes(): Int {
    val last = last_episode_to_air ?: return 0
    return seasons
      .orEmpty()
      .filter { it.season_number in 1 until last.season_number }
      .sumOf { it.episode_count ?: 0 } + last.episode_number
  }
}

data class TmdbSeason(
  val id: Long,
  val season_number: Int,
  val name: String?,
  val overview: String?,
  val air_date: String?,
  val vote_average: Float?,
  val episode_count: Int?,
  val episodes: List<TmdbEpisode>?,
)

data class TmdbEpisode(
  val id: Long,
  val season_number: Int,
  val episode_number: Int,
  val name: String?,
  val overview: String?,
  val air_date: String?,
  val runtime: Int?,
  val vote_average: Float?,
  val vote_count: Int?,
  @Transient val absoluteNumber: Int? = null,
)

data class TmdbPage(
  val results: List<TmdbTitle>,
  val total_pages: Int,
)

data class TmdbCollection(
  val id: Long,
  val name: String,
  val overview: String?,
  val parts: List<TmdbTitle>?,
)

data class TmdbFindResult(
  val movie_results: List<TmdbTitle>,
  val tv_results: List<TmdbTitle>,
)

data class TmdbCredits(
  val cast: List<TmdbTitle>,
  val crew: List<TmdbTitle>,
)
