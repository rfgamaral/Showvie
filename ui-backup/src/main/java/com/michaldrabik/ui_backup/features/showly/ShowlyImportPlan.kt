package com.michaldrabik.ui_backup.features.showly

import com.michaldrabik.ui_backup.model.BackupEpisode
import com.michaldrabik.ui_backup.model.BackupList
import com.michaldrabik.ui_backup.model.showly.ShowlyBackup.Title
import java.time.ZonedDateTime

internal data class ShowlyImportPlan(
  val shows: List<Title>,
  val movies: List<Title>,
  val savedShows: List<Title>,
  val savedMovies: List<Title>,
  val hiddenShows: List<Title>,
  val hiddenMovies: List<Title>,
  val episodes: List<BackupEpisode>,
  val ratings: List<Score>,
  val pinnedShows: List<Long>,
  val pinnedMovies: List<Long>,
  val onHold: List<Long>,
  val lists: List<BackupList>,
  val skipped: List<String>,
  val existing: Int = 0,
) {
  data class Score(
    val type: String,
    val tmdbId: Long?,
    val rating: Int,
    val ratedAt: ZonedDateTime,
    val showId: Long? = null,
    val season: Int? = null,
    val episode: Int? = null,
  )

  val count: Int
    get() = shows.size + movies.size + savedShows.size + savedMovies.size + hiddenShows.size + hiddenMovies.size +
      episodes.size + ratings.size + pinnedShows.size + pinnedMovies.size + onHold.size + lists.size +
      lists.sumOf { it.items.size }
}
