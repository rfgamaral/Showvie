package com.michaldrabik.repository.mappers

import com.michaldrabik.data_local.database.model.Movie
import com.michaldrabik.data_remote.tmdb.model.TmdbTitle
import com.michaldrabik.ui_model.IdImdb
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.IdTvdb
import com.michaldrabik.ui_model.Ids
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.Show as ShowDb

class IdsMapper @Inject constructor() {

  fun fromNetwork(title: TmdbTitle) =
    Ids(
      IdTmdb(title.id),
      IdTvdb(title.external_ids?.tvdb_id ?: -1),
      IdImdb(title.external_ids?.imdb_id.orEmpty()),
    )

  fun fromDatabase(show: ShowDb?) =
    Ids(
      IdTmdb(show?.idTmdb ?: -1),
      IdTvdb(show?.idTvdb ?: -1),
      IdImdb(show?.idImdb ?: ""),
    )

  fun fromDatabase(movie: Movie?) =
    Ids(
      IdTmdb(movie?.idTmdb ?: -1),
      IdTvdb(-1),
      IdImdb(movie?.idImdb ?: ""),
    )
}
