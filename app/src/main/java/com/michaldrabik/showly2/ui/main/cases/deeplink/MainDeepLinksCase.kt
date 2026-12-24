package com.michaldrabik.showly2.ui.main.cases.deeplink

import com.michaldrabik.common.Mode
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.tmdb.TmdbRemoteDataSource
import com.michaldrabik.repository.movies.MovieDetailsRepository
import com.michaldrabik.repository.shows.ShowDetailsRepository
import com.michaldrabik.showly2.utilities.deeplink.DeepLinkBundle
import com.michaldrabik.showly2.utilities.deeplink.DeepLinkSource
import com.michaldrabik.ui_model.IdImdb
import com.michaldrabik.ui_model.IdTmdb
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class MainDeepLinksCase @Inject constructor(
  private val tmdb: TmdbRemoteDataSource,
  private val mdbList: MdbListApi,
  private val shows: ShowDetailsRepository,
  private val movies: MovieDetailsRepository,
) {

  suspend fun resolve(source: DeepLinkSource): DeepLinkBundle =
    when (source) {
      is DeepLinkSource.SeasonSource -> resolve(source.show).copy(season = source)
      is DeepLinkSource.ImdbSource -> findByImdb(source.id)
      is DeepLinkSource.TmdbSource -> load(source.id, source.type)
      is DeepLinkSource.MdbListSource -> load(IdTmdb(mdbList.resolve(source.type.type, source.id)), source.type)
    }

  private suspend fun findByImdb(id: IdImdb): DeepLinkBundle {
    shows.find(id)?.let { return DeepLinkBundle(show = it) }
    movies.find(id)?.let { return DeepLinkBundle(movie = it) }
    val result = tmdb.findByImdbId(id.id)
    result.tv_results.firstOrNull()?.let { return load(IdTmdb(it.id), Mode.SHOWS) }
    result.movie_results.firstOrNull()?.let { return load(IdTmdb(it.id), Mode.MOVIES) }
    return DeepLinkBundle.EMPTY
  }

  private suspend fun load(
    id: IdTmdb,
    mode: Mode,
  ) = when (mode) {
    Mode.SHOWS -> DeepLinkBundle(show = shows.load(id))
    Mode.MOVIES -> DeepLinkBundle(movie = movies.load(id))
  }
}
