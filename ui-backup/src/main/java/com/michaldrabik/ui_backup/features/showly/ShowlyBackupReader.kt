package com.michaldrabik.ui_backup.features.showly

import android.content.Context
import android.net.Uri
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.ui_backup.R
import com.michaldrabik.ui_backup.features.showly.ShowlyImportPlan.Score
import com.michaldrabik.ui_backup.model.BackupEpisode
import com.michaldrabik.ui_backup.model.BackupList
import com.michaldrabik.ui_backup.model.showly.ShowlyBackup
import com.michaldrabik.ui_backup.model.showly.ShowlyBackup.Episode
import com.michaldrabik.ui_backup.model.showly.ShowlyBackup.Title
import com.squareup.moshi.JsonReader
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import okio.buffer
import okio.source
import javax.inject.Inject

internal class ShowlyBackupReader @Inject constructor(
  @ApplicationContext private val context: Context,
) {

  fun read(uri: Uri): ShowlyImportPlan {
    val adapter = Moshi
      .Builder()
      .add(KotlinJsonAdapterFactory())
      .build()
      .adapter(ShowlyBackup::class.java)
    val input = requireNotNull(context.contentResolver.openInputStream(uri))
    val backup = JsonReader.of(input.source().buffer()).use {
      val result = requireNotNull(adapter.fromJson(it))
      require(it.peek() == JsonReader.Token.END_DOCUMENT)
      result
    }
    require(backup.version == 2 && backup.platform == "android")
    requireNotNull(backup.createdAt.toUtcDateTime())
    return convert(backup)
  }

  private fun convert(backup: ShowlyBackup): ShowlyImportPlan {
    val skipped = mutableListOf<String>()
    val shows = backup.shows
    val movies = backup.movies
    val showTitles = shows.history + shows.watchlist + shows.hidden
    val names = showTitles.associate { it.id to it.title }

    val showIds = resolveIds(
      showTitles.map { it.id to it.tmdbId } +
        shows.ratings.map { it.id to it.tmdbId } +
        (shows.seasons + shows.seasonRatings).map { it.showId to it.showTmdbId },
    )
    val movieIds = resolveIds(
      (movies.history + movies.watchlist + movies.hidden).map { it.id to it.tmdbId } +
        movies.ratings.map { it.id to it.tmdbId },
    )

    fun valid(
      matches: Boolean,
      label: String,
    ): Boolean {
      if (!matches) skipped += context.getString(R.string.showlyUnmatched, label)
      return matches
    }

    fun titles(items: List<Title>) =
      items.filter {
        requireNotNull(it.addedAt.toUtcDateTime())
        it.updatedAt?.let { date -> requireNotNull(date.toUtcDateTime()) }
        valid(it.tmdbId > 0, it.title)
      }

    fun flags(
      ids: List<Long>,
      mapping: Map<Long, Long>,
    ) = ids.mapNotNull { id ->
      mapping[id].also { valid(it != null, context.getString(R.string.showlyFlag, id.toString())) }
    }

    fun episode(entry: Episode): BackupEpisode? {
      val showId = showIds[entry.showId]
      if (showId == null || entry.episodeTmdbId <= 0 || entry.season < 0 || entry.number < 1) {
        val show = names[entry.showId] ?: context.getString(R.string.showlyShowId, entry.showId.toString())
        val label = context.getString(R.string.showlyEpisode, show, entry.season, entry.number)
        skipped += context.getString(R.string.showlyUnmatched, label)
        return null
      }
      entry.watchedAt?.let { requireNotNull(it.toUtcDateTime()) }
      return BackupEpisode(entry.episodeTmdbId, showId, entry.number, entry.season, entry.watchedAt)
    }

    val ratings = buildList {
      fun addScores(
        scores: List<ShowlyBackup.Score>,
        type: String,
        label: Int,
      ) {
        for (score in scores) {
          if (!valid(score.tmdbId > 0, context.getString(label, score.id.toString()))) continue
          add(Score(type, score.tmdbId, score.rating, requireNotNull(score.ratedAt.toUtcDateTime())))
        }
      }
      addScores(shows.ratings, "show", R.string.showlyShowRating)
      addScores(movies.ratings, "movie", R.string.showlyMovieRating)
      for (score in shows.seasonRatings) {
        val label = context.getString(
          R.string.showlySeason,
          names[score.showId] ?: score.showId.toString(),
          score.season,
        )
        val matches = score.showTmdbId > 0 && score.season >= 0 && showIds[score.showId] == score.showTmdbId
        if (!valid(matches, label)) continue
        val date = requireNotNull(score.ratedAt.toUtcDateTime())
        add(Score("season", null, requireNotNull(score.rating), date, score.showTmdbId, score.season))
      }
      for (score in shows.episodeRatings) {
        val ep = episode(score) ?: continue
        val date = requireNotNull(score.ratedAt.toUtcDateTime())
        add(
          Score(
            "episode",
            ep.tmdbId,
            requireNotNull(score.rating),
            date,
            ep.showTmdbId,
            ep.seasonNumber,
            ep.episodeNumber,
          ),
        )
      }
    }
    require(ratings.all { it.rating in 1..10 })

    val lists = backup.lists.entries.map { list ->
      require(list.name.isNotBlank())
      requireNotNull(list.createdAt.toUtcDateTime())
      requireNotNull(list.updatedAt.toUtcDateTime())
      val items = list.items
        .sortedBy { it.rank }
        .filter {
          requireNotNull(it.listedAt.toUtcDateTime())
          requireNotNull(it.createdAt.toUtcDateTime())
          requireNotNull(it.updatedAt.toUtcDateTime())
          val label = context.getString(R.string.showlyListItem, list.name, it.rank)
          valid(it.tmdbId > 0 && (it.type == "show" || it.type == "movie"), label)
        }.distinctBy { it.type to it.tmdbId }
        .mapIndexed { index, item -> item.copy(rank = index + 1L) }
      BackupList(
        null,
        "",
        list.name,
        list.description,
        "private",
        items.size.toLong(),
        list.createdAt,
        list.updatedAt,
        items,
      )
    }
    return ShowlyImportPlan(
      shows = titles(shows.history),
      movies = titles(movies.history),
      savedShows = titles(shows.watchlist),
      savedMovies = titles(movies.watchlist),
      hiddenShows = titles(shows.hidden),
      hiddenMovies = titles(movies.hidden),
      episodes = shows.episodes.mapNotNull(::episode),
      ratings = ratings,
      pinnedShows = flags(shows.pinned, showIds),
      pinnedMovies = flags(movies.pinned, movieIds),
      onHold = flags(shows.onHold, showIds),
      lists = lists,
      skipped = skipped,
    )
  }

  private fun resolveIds(ids: List<Pair<Long, Long>>) =
    ids
      .filter { it.first > 0 && it.second > 0 }
      .distinct()
      .groupBy({ it.first }, { it.second })
      .mapNotNull { (id, matches) -> matches.singleOrNull()?.let { id to it } }
      .toMap()
}
