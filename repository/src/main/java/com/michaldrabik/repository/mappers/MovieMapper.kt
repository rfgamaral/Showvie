package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.MovieStatus
import java.time.LocalDate
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.Movie as MovieDb

class MovieMapper @Inject constructor(
  private val idsMapper: IdsMapper,
) {

  fun fromNetwork(movie: TmdbTitle): Movie {
    val date = movie.release_date?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
    return Movie(
      ids = idsMapper.fromNetwork(movie),
      title = movie.title.orEmpty(),
      year = date?.year ?: -1,
      overview = movie.overview.orEmpty(),
      released = date,
      runtime = movie.runtime ?: 0,
      country = movie.origin_country?.firstOrNull().orEmpty(),
      trailer = movie.trailer().orEmpty(),
      homepage = movie.homepage.orEmpty(),
      language = movie.original_language.orEmpty(),
      status = MovieStatus.fromKey(movie.status?.lowercase()),
      rating = movie.vote_average ?: 0F,
      votes = movie.vote_count ?: 0,
      genres = movie.genreSlugs(isShow = false),
      updatedAt = if (movie.status == null) 0 else nowUtcMillis(),
      createdAt = nowUtcMillis(),
    )
  }

  fun fromDatabase(movie: MovieDb) =
    Movie(
      idsMapper.fromDatabase(movie),
      movie.title,
      movie.year,
      movie.overview,
      if (movie.released.isBlank()) null else LocalDate.parse(movie.released),
      movie.runtime,
      movie.country,
      movie.trailer,
      movie.homepage,
      movie.language,
      MovieStatus.fromKey(movie.status),
      movie.rating,
      movie.votes,
      movie.genres.split(","),
      movie.updatedAt,
      movie.createdAt,
    )

  fun toDatabase(movie: Movie) =
    MovieDb(
      movie.ids.tmdb.id,
      movie.ids.imdb.id,
      movie.title,
      movie.year,
      movie.overview,
      movie.released?.toString() ?: "",
      movie.runtime,
      movie.country,
      movie.trailer,
      movie.language,
      movie.homepage,
      movie.status.key,
      movie.rating,
      movie.votes,
      movie.genres.joinToString(","),
      movie.updatedAt,
      movie.createdAt,
    )
}
