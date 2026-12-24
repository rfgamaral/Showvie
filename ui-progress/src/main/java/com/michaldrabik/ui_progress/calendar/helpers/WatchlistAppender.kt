package com.michaldrabik.ui_progress.calendar.helpers

import com.michaldrabik.common.extensions.toZonedDateTime
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.data_local.database.model.Season
import com.michaldrabik.ui_model.Show
import javax.inject.Inject

class WatchlistAppender @Inject constructor() {

  fun appendWatchlistShows(
    shows: List<Show>,
    seasons: MutableList<Season>,
    episodes: MutableList<Episode>,
  ) {
    val premieres = episodes
      .filter { it.seasonNumber == 1 && it.episodeNumber == 1 }
      .map { it.idShowTmdb }
      .toMutableSet()
    for (show in shows) {
      if (show.firstAired.isBlank() || !premieres.add(show.tmdbId)) continue
      val season = seasons.firstOrNull { it.idShowTmdb == show.tmdbId && it.seasonNumber == 1 }
        ?: createWatchlistSeason(show).also { seasons.add(it) }
      episodes.add(createWatchlistEpisode(show, season))
    }
  }

  private fun createWatchlistSeason(show: Show) =
    Season(
      idTmdb = -show.tmdbId,
      idShowTmdb = show.tmdbId,
      seasonNumber = 1,
      seasonTitle = "",
      seasonOverview = "",
      seasonFirstAired = show.firstAired.toZonedDateTime(),
      episodesCount = 1,
      episodesAiredCount = 0,
      rating = null,
      isWatched = false,
    )

  private fun createWatchlistEpisode(
    show: Show,
    season: Season,
  ) = Episode(
    idTmdb = -show.tmdbId,
    idSeason = season.idTmdb,
    idShowTmdb = show.tmdbId,
    seasonNumber = 1,
    episodeNumber = 1,
    episodeNumberAbs = null,
    episodeOverview = "",
    title = "",
    firstAired = show.firstAired.toZonedDateTime(),
    rating = 0.0f,
    runtime = 0,
    votesCount = 0,
    isWatched = false,
    lastWatchedAt = null,
  )
}
