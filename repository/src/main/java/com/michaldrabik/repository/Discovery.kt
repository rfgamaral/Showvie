package com.michaldrabik.repository

import com.michaldrabik.common.Mode
import com.michaldrabik.ui_model.DiscoverFeed
import com.michaldrabik.ui_model.Genre
import com.michaldrabik.ui_model.Network
import java.time.LocalDate

internal fun DiscoverFeed.tmdbFilters(
  mode: Mode,
  genres: List<Genre>,
  networks: List<Network> = emptyList(),
): Map<String, String> {
  val filters = mutableMapOf<String, String>()
  if (this == DiscoverFeed.TRENDING && genres.isEmpty() && networks.isEmpty()) return filters
  val shows = mode == Mode.SHOWS
  val date = if (shows) "first_air_date" else "primary_release_date"
  val today = LocalDate.now()
  filters["sort_by"] = "popularity.desc"
  when (this) {
    DiscoverFeed.ANTICIPATED -> filters["$date.gte"] = today.plusDays(1).toString()
    DiscoverFeed.RECENT -> {
      filters["$date.gte"] = today.minusMonths(3).toString()
      filters["$date.lte"] = today.toString()
    }
    else -> Unit
  }
  val genreIds = genres.mapNotNull { if (shows) it.showId else it.movieId }.distinct()
  val keywords = genres.filter { (if (shows) it.showId else it.movieId) == null }.mapNotNull { it.keyword }
  if (genreIds.isNotEmpty()) filters["with_genres"] = genreIds.joinToString("|")
  if (keywords.isNotEmpty()) filters["with_keywords"] = keywords.joinToString("|")
  if (networks.isNotEmpty()) filters["with_networks"] = networks.joinToString("|") { it.tmdbIds }
  return filters
}
