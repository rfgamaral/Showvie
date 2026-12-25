package com.michaldrabik.ui_base.common.sheets.context_menu.show.cases

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.data_remote.RemoteDataSource
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.IdTmdb
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.withContext
import javax.inject.Inject

@ViewModelScoped
class ShowContextMenuMyShowsCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val remoteSource: RemoteDataSource,
  private val mappers: Mappers,
  private val settingsRepository: SettingsRepository,
) {

  suspend fun loadSeasons(tmdbId: IdTmdb) =
    withContext(dispatchers.IO) {
      val specials = settingsRepository.load().specialSeasonsEnabled
      remoteSource.tmdb
        .fetchSeasons(tmdbId.id)
        .map { mappers.season.fromNetwork(it) }
        .filter { it.episodes.isNotEmpty() && (specials || !it.isSpecial()) }
    }
}
