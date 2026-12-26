package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_local.database.model.MovieRatings
import com.michaldrabik.data_local.database.model.ShowRatings
import com.michaldrabik.data_remote.mdblist.model.Media
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ratings
import javax.inject.Inject

class RatingsMapper @Inject constructor() {

  fun fromNetwork(data: Media): Ratings {
    fun source(
      name: String,
      suffix: String = "",
    ) = data.ratings.firstOrNull { it.source == name }?.value?.let {
      Ratings.Value(it.toString().removeSuffix(".0") + suffix, false)
    }
    return Ratings(
      score = data.score?.takeIf { it > 0 }?.let { Ratings.Value(it.toString().removeSuffix(".0") + "%", false) },
      imdb = source("imdb"),
      metascore = source("metacritic"),
      rottenTomatoes = source("tomatoes", "%"),
      mdbListId = data.ids.mdblist,
    )
  }

  fun fromDatabase(entity: MovieRatings) =
    Ratings(
      score = Ratings.Value(entity.score, false),
      imdb = Ratings.Value(entity.imdb, false),
      rottenTomatoes = Ratings.Value(entity.rottenTomatoes, false),
      mdbListId = entity.mdbListId,
      metascore = Ratings.Value(entity.metascore, false),
    )

  fun fromDatabase(entity: ShowRatings) =
    Ratings(
      score = Ratings.Value(entity.score, false),
      imdb = Ratings.Value(entity.imdb, false),
      rottenTomatoes = Ratings.Value(entity.rottenTomatoes, false),
      mdbListId = entity.mdbListId,
      metascore = Ratings.Value(entity.metascore, false),
    )

  fun toMovieDatabase(
    idTmdb: IdTmdb,
    ratings: Ratings,
  ) = MovieRatings(
    id = 0,
    idTmdb = idTmdb.id,
    score = ratings.score?.value,
    imdb = ratings.imdb?.value,
    metascore = ratings.metascore?.value,
    rottenTomatoes = ratings.rottenTomatoes?.value,
    mdbListId = ratings.mdbListId,
    createdAt = nowUtcMillis(),
    updatedAt = nowUtcMillis(),
  )

  fun toShowDatabase(
    idTmdb: IdTmdb,
    ratings: Ratings,
  ) = ShowRatings(
    id = 0,
    idTmdb = idTmdb.id,
    score = ratings.score?.value,
    imdb = ratings.imdb?.value,
    metascore = ratings.metascore?.value,
    rottenTomatoes = ratings.rottenTomatoes?.value,
    mdbListId = ratings.mdbListId,
    createdAt = nowUtcMillis(),
    updatedAt = nowUtcMillis(),
  )
}
