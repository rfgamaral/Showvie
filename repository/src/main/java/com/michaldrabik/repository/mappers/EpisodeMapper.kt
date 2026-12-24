package com.michaldrabik.repository.mappers

import com.michaldrabik.data_remote.tmdb.model.TmdbEpisode
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Season
import java.time.ZonedDateTime
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.Episode as EpisodeDb

class EpisodeMapper @Inject constructor() {

  fun fromNetwork(episode: TmdbEpisode) =
    Episode(
      season = episode.season_number,
      number = episode.episode_number,
      title = episode.name.orEmpty(),
      ids = Ids.EMPTY.copy(tmdb = IdTmdb(episode.id)),
      overview = episode.overview.orEmpty(),
      rating = episode.vote_average ?: 0F,
      votes = episode.vote_count ?: 0,
      firstAired = episode.air_date.toAirDate(),
      runtime = episode.runtime ?: 0,
      numberAbs = episode.absoluteNumber,
      lastWatchedAt = null,
    )

  fun toDatabase(
    episode: Episode,
    season: Season,
    showId: IdTmdb,
    isWatched: Boolean,
    lastWatchedAt: ZonedDateTime?,
  ): EpisodeDb =
    EpisodeDb(
      idTmdb = episode.ids.tmdb.id,
      idSeason = season.ids.tmdb.id,
      idShowTmdb = showId.id,
      seasonNumber = season.number,
      episodeNumber = episode.number,
      episodeNumberAbs = episode.numberAbs,
      episodeOverview = episode.overview,
      title = episode.title,
      firstAired = episode.firstAired,
      rating = episode.rating,
      runtime = episode.runtime,
      votesCount = episode.votes,
      isWatched = isWatched,
      lastWatchedAt = lastWatchedAt,
    )

  fun fromDatabase(episodeDb: EpisodeDb) =
    Episode(
      ids = Ids.EMPTY.copy(tmdb = IdTmdb(episodeDb.idTmdb)),
      title = episodeDb.title,
      number = episodeDb.episodeNumber,
      numberAbs = episodeDb.episodeNumberAbs,
      season = episodeDb.seasonNumber,
      overview = episodeDb.episodeOverview,
      firstAired = episodeDb.firstAired,
      rating = episodeDb.rating,
      runtime = episodeDb.runtime,
      votes = episodeDb.votesCount,
      lastWatchedAt = episodeDb.lastWatchedAt,
    )
}
