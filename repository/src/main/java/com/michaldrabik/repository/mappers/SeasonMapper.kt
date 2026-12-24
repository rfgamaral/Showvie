package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.data_remote.tmdb.model.TmdbSeason
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Season
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.Season as SeasonDb

class SeasonMapper @Inject constructor(
  private val episodeMapper: EpisodeMapper,
) {

  fun fromNetwork(season: TmdbSeason): Season {
    val episodes = season.episodes.orEmpty().map(episodeMapper::fromNetwork)
    val now = nowUtc()
    return Season(
      ids = Ids.EMPTY.copy(tmdb = IdTmdb(season.id)),
      number = season.season_number,
      episodeCount = episodes.size,
      airedEpisodes = episodes.count { it.firstAired?.isBefore(now) == true },
      title = season.name.orEmpty(),
      firstAired = season.air_date.toAirDate(),
      overview = season.overview.orEmpty(),
      rating = season.vote_average ?: 0F,
      episodes = episodes,
    )
  }

  fun fromDatabase(
    seasonDb: SeasonDb,
    episodes: List<Episode> = emptyList(),
  ) = Season(
    Ids.EMPTY.copy(tmdb = IdTmdb(seasonDb.idTmdb)),
    seasonDb.seasonNumber,
    seasonDb.episodesCount,
    seasonDb.episodesAiredCount,
    seasonDb.seasonTitle,
    seasonDb.seasonFirstAired,
    seasonDb.seasonOverview,
    seasonDb.rating ?: -1F,
    episodes.map { episodeMapper.fromDatabase(it) },
  )

  fun toDatabase(
    season: Season,
    showId: IdTmdb,
    isWatched: Boolean,
  ): SeasonDb =
    SeasonDb(
      season.ids.tmdb.id,
      showId.id,
      season.number,
      season.title,
      season.overview,
      season.firstAired,
      season.episodeCount,
      season.airedEpisodes,
      season.rating,
      isWatched,
    )
}
