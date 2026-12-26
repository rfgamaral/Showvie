package com.michaldrabik.ui_backup.model.showly

import com.michaldrabik.ui_backup.model.BackupListItem
import com.squareup.moshi.Json

internal data class ShowlyBackup(
  val version: Int,
  val platform: String,
  val createdAt: String,
  val shows: Shows,
  val movies: Movies,
  val lists: Lists,
) {
  data class Shows(
    @Json(name = "cH") val history: List<Title>,
    @Json(name = "cW") val watchlist: List<Title>,
    @Json(name = "cHid") val hidden: List<Title>,
    @Json(name = "pEp") val episodes: List<Episode>,
    @Json(name = "pSe") val seasons: List<Season>,
    @Json(name = "pP") val pinned: List<Long>,
    @Json(name = "pOH") val onHold: List<Long>,
    @Json(name = "rS") val ratings: List<Score>,
    @Json(name = "rSe") val seasonRatings: List<Season>,
    @Json(name = "rEp") val episodeRatings: List<Episode>,
  )

  data class Movies(
    @Json(name = "cH") val history: List<Title>,
    @Json(name = "cW") val watchlist: List<Title>,
    @Json(name = "cHid") val hidden: List<Title>,
    @Json(name = "pP") val pinned: List<Long>,
    @Json(name = "rM") val ratings: List<Score>,
  )

  data class Title(
    val id: Long,
    @Json(name = "tmId") val tmdbId: Long,
    @Json(name = "t") val title: String,
    @Json(name = "a") val addedAt: String,
    @Json(name = "u") val updatedAt: String? = null,
  )

  data class Score(
    val id: Long,
    @Json(name = "tmId") val tmdbId: Long,
    @Json(name = "r") val rating: Int,
    @Json(name = "rA") val ratedAt: String,
  )

  data class Season(
    @Json(name = "sId") val showId: Long,
    @Json(name = "stmId") val showTmdbId: Long,
    @Json(name = "sN") val season: Int,
    @Json(name = "r") val rating: Int? = null,
    @Json(name = "rA") val ratedAt: String? = null,
  )

  data class Episode(
    @Json(name = "sId") val showId: Long,
    @Json(name = "stmId") val episodeTmdbId: Long,
    @Json(name = "sN") val season: Int,
    @Json(name = "eN") val number: Int,
    @Json(name = "a") val watchedAt: String? = null,
    @Json(name = "r") val rating: Int? = null,
    @Json(name = "rA") val ratedAt: String? = null,
  )

  data class Lists(
    @Json(name = "l") val entries: List<CustomList>,
  )

  data class CustomList(
    @Json(name = "n") val name: String,
    @Json(name = "d") val description: String?,
    @Json(name = "c") val createdAt: String,
    @Json(name = "u") val updatedAt: String,
    @Json(name = "it") val items: List<BackupListItem>,
  )
}
