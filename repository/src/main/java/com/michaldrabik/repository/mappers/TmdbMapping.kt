package com.michaldrabik.repository.mappers

import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.ui_model.Genre
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

internal fun String?.toAirDate(): ZonedDateTime? =
  this?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it).atStartOfDay(ZoneId.systemDefault()) }

internal fun TmdbTitle.genreSlugs(isShow: Boolean): List<String> {
  val ids = genre_ids ?: genres.orEmpty().map { it.id }
  val tags = (keywords?.results ?: keywords?.keywords).orEmpty().map { it.id }
  return Genre.entries
    .filter {
      val id = if (isShow) it.showId else it.movieId
      id in ids || it.keyword in tags
    }.map { it.slug }
}
