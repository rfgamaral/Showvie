package com.michaldrabik.ui_backup.features.showly

import android.content.Context
import com.michaldrabik.common.Mode
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.ui_backup.R
import com.michaldrabik.ui_backup.model.BackupEpisode
import com.michaldrabik.ui_backup.model.showly.ShowlyBackup.Title
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

internal class ShowlyImportCatalog @Inject constructor(
  @ApplicationContext private val context: Context,
  private val local: LocalDataSource,
  private val catalog: SyncCatalog,
) {
  suspend fun verify(
    plan: ShowlyImportPlan,
    progress: (Int, Int) -> Unit,
  ): ShowlyImportPlan {
    val shows = plan.shows + plan.savedShows + plan.hiddenShows
    val movies = plan.movies + plan.savedMovies + plan.hiddenMovies
    val watches = plan.episodes.groupBy { it.showTmdbId }
    val scores = plan.ratings.filter { it.showId != null }.groupBy { requireNotNull(it.showId) }
    val series = plan.shows.map { it.tmdbId }.toSet() + watches.keys + scores.keys
    val entries = plan.lists.flatMap { it.items }

    fun ids(mode: Mode) =
      buildSet {
        addAll((if (mode == Mode.SHOWS) shows else movies).map { it.tmdbId })
        addAll(entries.filter { it.type == mode.type }.map { it.tmdbId })
        addAll(plan.ratings.filter { it.type == mode.type }.mapNotNull { it.tmdbId })
        if (mode == Mode.SHOWS) addAll(series)
      }

    val requested = Mode.entries.associateWith(::ids)
    val total = requested.values.sumOf { it.size } + series.size
    var done = 0
    progress(done, total)
    val missing = Mode.entries.associate { mode ->
      val unavailable = mutableSetOf<Long>()
      for (batch in requested.getValue(mode).chunked(16)) {
        unavailable += catalog.ensure(mode, batch, skipUnavailable = true)
        done += batch.size
        progress(done, total)
      }
      mode.type to unavailable
    }

    val skipped = plan.skipped.toMutableList()

    fun available(
      ok: Boolean,
      label: String,
    ): Boolean {
      if (!ok) skipped += context.getString(R.string.showlyUnavailable, label)
      return ok
    }

    fun titles(
      items: List<Title>,
      mode: Mode,
    ) = items.filter { available(it.tmdbId !in missing.getValue(mode.type), it.title) }

    val episodes = mutableListOf<BackupEpisode>()
    val ratings = plan.ratings.filterTo(mutableListOf()) {
      if (it.showId != null) return@filterTo false
      val label = if (it.type == "show") R.string.showlyMissingShowRating else R.string.showlyMissingMovieRating
      available(it.tmdbId !in missing.getValue(it.type), context.getString(label, it.tmdbId.toString()))
    }
    val names = shows.associate { it.tmdbId to it.title }
    for (id in series) {
      val watched = watches[id].orEmpty()
      val rated = scores[id].orEmpty()
      val expected = watched.map { it.tmdbId }.toSet() + rated.mapNotNull { it.tmdbId }
      if (id !in missing.getValue("show")) catalog.ensureEpisodes(id, expected, skipUnavailable = true)
      val cached = local.episodes.getAllByShowId(id).associateBy { it.idTmdb }
      val title = names[id] ?: local.shows.getById(id)?.title ?: "TMDB $id"

      fun matches(
        tmdbId: Long,
        season: Int,
        number: Int,
      ): Boolean {
        val ep = cached[tmdbId]
        if (ep?.seasonNumber == season && ep.episodeNumber == number) return true
        val label = context.getString(R.string.showlyEpisode, title, season, number)
        skipped += context.getString(R.string.showlyUnavailable, label)
        return false
      }

      watched.filterTo(episodes) { matches(it.tmdbId, it.seasonNumber, it.episodeNumber) }
      for (score in rated) {
        val season = requireNotNull(score.season)
        if (score.episode != null) {
          if (matches(requireNotNull(score.tmdbId), season, score.episode)) ratings += score
        } else {
          val match = local.seasons.getAllByShowId(id).singleOrNull { it.seasonNumber == season }
          if (available(match != null, context.getString(R.string.showlySeason, title, season))) {
            ratings += score.copy(tmdbId = requireNotNull(match).idTmdb)
          }
        }
      }
      progress(++done, total)
    }
    val lists = plan.lists.map { list ->
      val items = list.items.filter {
        available(
          it.tmdbId !in missing.getValue(it.type),
          context.getString(R.string.showlyListItem, list.name, it.rank),
        )
      }
      list.copy(items = items, itemCount = items.size.toLong())
    }
    return plan.copy(
      shows = titles(plan.shows, Mode.SHOWS),
      movies = titles(plan.movies, Mode.MOVIES),
      savedShows = titles(plan.savedShows, Mode.SHOWS),
      savedMovies = titles(plan.savedMovies, Mode.MOVIES),
      hiddenShows = titles(plan.hiddenShows, Mode.SHOWS),
      hiddenMovies = titles(plan.hiddenMovies, Mode.MOVIES),
      episodes = episodes,
      ratings = ratings,
      lists = lists,
      skipped = skipped,
    )
  }
}
