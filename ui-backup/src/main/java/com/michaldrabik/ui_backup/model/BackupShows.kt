package com.michaldrabik.ui_backup.model

import com.squareup.moshi.Json

data class BackupShows(
  @Json(name = "cH") val collectionHistory: List<BackupShow> = emptyList(),
  @Json(name = "cW") val collectionWatchlist: List<BackupShow> = emptyList(),
  @Json(name = "cHid") val collectionHidden: List<BackupShow> = emptyList(),
  @Json(name = "pEp") val progressEpisodes: List<BackupEpisode> = emptyList(),
  @Json(name = "pF") val progressFirstWatches: Map<Long, String> = emptyMap(),
  @Json(name = "pP") val progressPinned: List<Long> = emptyList(),
  @Json(name = "pOH") val progressOnHold: List<Long> = emptyList(),
  @Json(name = "rS") val ratingsShows: List<BackupShowRating> = emptyList(),
  @Json(name = "rSe") val ratingsSeasons: List<BackupSeasonRating> = emptyList(),
  @Json(name = "rEp") val ratingsEpisodes: List<BackupEpisodeRating> = emptyList(),
)

data class BackupShow(
  @Json(name = "tmId") val tmdbId: Long,
  @Json(name = "t") val title: String,
  @Json(name = "a") val addedAt: String,
  @Json(name = "u") val updatedAt: String,
  @Json(name = "f") val firstWatchedAt: String? = null,
)

data class BackupEpisode(
  @Json(name = "tmId") val tmdbId: Long,
  @Json(name = "stmId") val showTmdbId: Long,
  @Json(name = "eN") val episodeNumber: Int,
  @Json(name = "sN") val seasonNumber: Int,
  @Json(name = "a") val addedAt: String?,
)

// Ratings

data class BackupShowRating(
  @Json(name = "tmId") val tmdbId: Long,
  @Json(name = "r") val rating: Float,
  @Json(name = "rA") val ratedAt: String,
)

data class BackupSeasonRating(
  @Json(name = "tmId") val tmdbId: Long,
  @Json(name = "stmId") val showTmdbId: Long,
  @Json(name = "sN") val seasonNumber: Int,
  @Json(name = "r") val rating: Float,
  @Json(name = "rA") val ratedAt: String,
)

data class BackupEpisodeRating(
  @Json(name = "tmId") val tmdbId: Long,
  @Json(name = "stmId") val showTmdbId: Long,
  @Json(name = "sN") val seasonNumber: Int,
  @Json(name = "eN") val episodeNumber: Int,
  @Json(name = "r") val rating: Float,
  @Json(name = "rA") val ratedAt: String,
)
