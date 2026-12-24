package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.ShowStatus
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.Show as ShowDb

class ShowMapper @Inject constructor(
  private val idsMapper: IdsMapper,
) {

  fun fromNetwork(show: TmdbTitle): Show {
    val date = show.first_air_date.toAirDate()
    return Show(
      ids = idsMapper.fromNetwork(show),
      title = show.name.orEmpty(),
      year = date?.year ?: -1,
      overview = show.overview.orEmpty(),
      firstAired = date?.toString().orEmpty(),
      runtime = show.episode_run_time?.firstOrNull { it > 0 } ?: show.last_episode_to_air?.runtime ?: 0,
      certification = show.content_ratings
        ?.results
        ?.firstOrNull { it.iso_3166_1 == "US" }
        ?.rating
        .orEmpty(),
      network = show.networks
        ?.firstOrNull()
        ?.name
        .orEmpty(),
      country = show.origin_country?.firstOrNull().orEmpty(),
      trailer = show.trailer().orEmpty(),
      homepage = show.homepage.orEmpty(),
      status = ShowStatus.fromKey(show.status?.lowercase()),
      rating = show.vote_average ?: 0F,
      votes = show.vote_count ?: 0,
      genres = show.genreSlugs(isShow = true),
      airedEpisodes = show.airedEpisodes(),
      createdAt = nowUtcMillis(),
      updatedAt = if (show.status == null) 0 else nowUtcMillis(),
    )
  }

  fun fromDatabase(show: ShowDb) =
    Show(
      idsMapper.fromDatabase(show),
      show.title,
      show.year,
      show.overview,
      show.firstAired,
      show.runtime,
      show.certification,
      show.network,
      show.country,
      show.trailer,
      show.homepage,
      ShowStatus.fromKey(show.status),
      show.rating,
      show.votes,
      show.genres.split(","),
      show.airedEpisodes,
      show.createdAt,
      show.updatedAt,
    )

  fun toDatabase(show: Show) =
    ShowDb(
      show.tmdbId,
      show.ids.tvdb.id,
      show.ids.imdb.id,
      show.title,
      show.year,
      show.overview,
      show.firstAired,
      show.runtime,
      show.certification,
      show.network,
      show.country,
      show.trailer,
      show.homepage,
      show.status.key,
      show.rating,
      show.votes,
      show.genres.joinToString(","),
      show.airedEpisodes,
      show.createdAt,
      show.updatedAt,
    )
}
