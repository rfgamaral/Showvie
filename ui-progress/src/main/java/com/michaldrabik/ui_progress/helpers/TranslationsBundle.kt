package com.michaldrabik.ui_progress.helpers

import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.Translation

data class TranslationsBundle(
  val show: Translation? = null,
  val episode: Translation? = null,
) {
  fun isMissing(forEpisode: Episode?) = show == null || (forEpisode != null && episode == null)
}
