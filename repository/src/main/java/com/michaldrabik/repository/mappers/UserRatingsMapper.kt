package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.data_remote.mdblist.model.RatingItem
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.UserRating
import javax.inject.Inject

class UserRatingsMapper @Inject constructor() {

  fun fromDatabase(entity: Rating) = UserRating(IdTmdb(entity.idTmdb), entity.rating, entity.ratedAt)

  fun fromNetwork(
    item: RatingItem,
    type: String,
  ): Rating {
    val title = requireNotNull(
      when (type) {
        "show" -> item.show
        "movie" -> item.movie
        "season" -> item.season
        "episode" -> item.episode
        else -> error("Invalid rating type")
      },
    )
    val now = nowUtc()
    return Rating(
      idTmdb = title.ids.tmdb,
      type = type,
      rating = item.rating_precise ?: item.rating,
      seasonNumber = item.season?.number ?: item.episode?.season,
      episodeNumber = item.episode?.number,
      ratedAt = requireNotNull(item.rated_at.toUtcDateTime()),
      createdAt = now,
      updatedAt = now,
      idShowTmdb = title.show?.ids?.tmdb,
    )
  }

  fun toNetwork(
    ratings: List<Rating>,
    remove: Boolean = false,
  ): SyncRequest {
    val shows = mutableListOf<SyncRequest.Change>()
    val movies = mutableListOf<SyncRequest.Change>()
    val episodes = mutableListOf<SyncRequest.Change>()
    for (item in ratings) {
      val rating = item.rating.takeUnless { remove }
      val date = item.ratedAt
        .toInstant()
        .toString()
        .takeUnless { remove }
      val change = SyncRequest.Change(TmdbId(item.idTmdb), rating = rating, rated_at = date)
      when (item.type) {
        "show" -> shows += change
        "movie" -> movies += change
        "episode" -> episodes += change
        "season" -> shows += SyncRequest.Change(
          ids = TmdbId(requireNotNull(item.idShowTmdb)),
          seasons = listOf(SyncRequest.Season(requireNotNull(item.seasonNumber), rating, date)),
        )
        else -> error("Invalid rating type")
      }
    }
    return SyncRequest(movies = movies, shows = shows, episodes = episodes)
  }
}
