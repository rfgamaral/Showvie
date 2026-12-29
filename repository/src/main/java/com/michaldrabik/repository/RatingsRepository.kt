package com.michaldrabik.repository

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.database.model.Rating
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.mappers.UserRatingsMapper
import com.michaldrabik.repository.movies.ratings.MoviesRatingsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ratings.ShowsRatingsRepository
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.UserRating
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RatingsRepository @Inject constructor(
  val shows: ShowsRatingsRepository,
  val movies: MoviesRatingsRepository,
  private val local: LocalDataSource,
  private val session: MdbListSession,
  private val settings: SettingsRepository,
  private val transactions: TransactionsProvider,
  private val mapper: UserRatingsMapper,
) {

  suspend fun load(
    id: IdTmdb,
    type: String,
  ): UserRating =
    local.ratings
      .getAllByType(listOf(id.id), type)
      .firstOrNull()
      ?.let(mapper::fromDatabase) ?: UserRating.EMPTY

  suspend fun canUpload() = session.isAuthorized() && settings.load().mdbListQuickSyncEnabled

  suspend fun setRating(
    id: IdTmdb,
    type: String,
    rating: Float?,
    showId: IdTmdb?,
    seasonNumber: Int?,
    episodeNumber: Int?,
  ): Boolean {
    require(rating == null || (rating in 1F..10F && rating % 0.5F == 0F))
    val now = nowUtc()
    val entity = Rating(
      idTmdb = id.id,
      type = type,
      rating = rating ?: 0F,
      seasonNumber = seasonNumber,
      episodeNumber = episodeNumber,
      ratedAt = now,
      createdAt = now,
      updatedAt = now,
      idShowTmdb = showId?.id,
    )
    val shouldUpload = canUpload()
    val action = Type.entries.single { it.ratingType == type }
    transactions.withTransaction {
      if (rating == null) local.ratings.deleteByType(id.id, type) else local.ratings.replace(entity)
      if (shouldUpload) {
        val change = MdbListSyncQueue(idTmdb = id.id, type = action, remove = rating == null, rating = entity)
        local.mdbListSyncQueue.insert(listOf(change))
      } else {
        local.mdbListSyncQueue.deleteAll(listOf(id.id), action)
      }
    }
    return shouldUpload
  }

  suspend fun setRatings(ratings: Map<RatingPrompt, Float>): Boolean =
    transactions.withTransaction {
      ratings
        .map { (prompt, rating) ->
          with(prompt) { setRating(id, type.name.lowercase(), rating, showId, seasonNumber, episodeNumber) }
        }.any { it }
    }
}
