package com.michaldrabik.ui_progress.helpers

import com.michaldrabik.common.Config
import com.michaldrabik.repository.TranslationsRepository
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.Translation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject

class ProgressTranslations @Inject constructor(
  private val repository: TranslationsRepository,
) {
  private val showLocks = mutableMapOf<IdTmdb, Mutex>()

  suspend fun load(
    show: Show,
    episode: Episode?,
    current: TranslationsBundle?,
  ): TranslationsBundle? {
    val language = repository.getLanguage()
    if (language == Config.DEFAULT_LANGUAGE || current == null) return null
    val id = show.ids.tmdb
    return showLocks.getOrPut(id) { Mutex() }.withLock {
      var result = current
      try {
        if (result.show == null) {
          result = result.copy(show = repository.loadTranslation(show, language) ?: Translation.EMPTY)
        }
        if (episode != null && result.episode == null) {
          result = result.copy(episode = repository.loadTranslation(episode, id, language) ?: Translation.EMPTY)
        }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        Timber.w(error)
      }
      result.takeIf { language == repository.getLanguage() }
    }
  }
}
