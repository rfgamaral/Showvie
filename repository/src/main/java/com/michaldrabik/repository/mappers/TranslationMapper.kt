package com.michaldrabik.repository.mappers

import com.michaldrabik.data_local.database.model.EpisodeTranslation
import com.michaldrabik.data_local.database.model.MovieTranslation
import com.michaldrabik.data_local.database.model.ShowTranslation
import com.michaldrabik.data_remote.tmdb.model.TmdbEpisode
import com.michaldrabik.data_remote.tmdb.model.TmdbTranslation
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.SeasonTranslation
import com.michaldrabik.ui_model.Translation
import javax.inject.Inject

class TranslationMapper @Inject constructor() {

  fun fromNetwork(value: TmdbTranslation?) =
    Translation(
      title = value?.data?.title ?: value?.data?.name.orEmpty(),
      overview = value?.data?.overview.orEmpty(),
      language = value?.iso_639_1.orEmpty(),
    )

  fun fromNetwork(
    episode: TmdbEpisode,
    language: String,
  ) = SeasonTranslation(
    ids = Ids.EMPTY.copy(tmdb = IdTmdb(episode.id)),
    seasonNumber = episode.season_number,
    episodeNumber = episode.episode_number,
    title = episode.name.orEmpty(),
    overview = episode.overview.orEmpty(),
    language = language,
  )

  fun fromDatabase(value: ShowTranslation?) =
    Translation(
      title = value?.title ?: "",
      overview = value?.overview ?: "",
      language = value?.language ?: "",
    )

  fun fromDatabase(value: MovieTranslation?) =
    Translation(
      title = value?.title ?: "",
      overview = value?.overview ?: "",
      language = value?.language ?: "",
    )

  fun fromDatabase(value: EpisodeTranslation?) =
    Translation(
      title = value?.title ?: "",
      overview = value?.overview ?: "",
      language = value?.language ?: "",
    )
}
