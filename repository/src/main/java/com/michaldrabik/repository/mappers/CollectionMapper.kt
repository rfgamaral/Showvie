package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.data_remote.tmdb.model.TmdbCollection
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.MovieCollection
import java.time.ZonedDateTime
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.MovieCollection as MovieCollectionEntity

class CollectionMapper @Inject constructor() {

  fun fromNetwork(input: TmdbCollection): MovieCollection =
    MovieCollection(
      id = IdTmdb(input.id),
      name = input.name,
      description = input.overview.orEmpty(),
      itemCount = input.parts.orEmpty().size,
    )

  fun fromEntity(input: MovieCollectionEntity): MovieCollection =
    MovieCollection(
      id = IdTmdb(input.idTmdb),
      name = input.name,
      description = input.description,
      itemCount = input.itemCount,
    )

  fun toEntity(
    movieId: Long,
    input: MovieCollection,
    updatedAt: ZonedDateTime = nowUtc(),
    createdAt: ZonedDateTime = nowUtc(),
  ): MovieCollectionEntity =
    MovieCollectionEntity(
      idTmdb = input.id.id,
      idTmdbMovie = movieId,
      name = input.name,
      description = input.description,
      itemCount = input.itemCount,
      updatedAt = updatedAt,
      createdAt = createdAt,
    )
}
