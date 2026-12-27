package com.michaldrabik.repository.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import com.michaldrabik.ui_model.RatingType
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class SettingsRatingsRepository @Inject constructor(
  @Named("miscPreferences") private val preferences: SharedPreferences,
  private val settings: SettingsRepository,
) {

  companion object Key {
    private const val QUICK_RATINGS = "QUICK_RATINGS"
    private const val RATING_REMINDERS = "RATING_REMINDERS"
  }

  var quickRatings: Set<RatingType>
    get() = load(QUICK_RATINGS)
    set(value) = save(QUICK_RATINGS, value)

  var reminders: Set<RatingType>
    get() = load(RATING_REMINDERS)
    set(value) = save(RATING_REMINDERS, value)

  fun isSelected(
    type: RatingType,
    quick: Boolean,
  ): Boolean {
    val key = if (quick) QUICK_RATINGS else RATING_REMINDERS
    return type.name in preferences.getStringSet(key, null).orEmpty()
  }

  private fun load(key: String): Set<RatingType> {
    val names = preferences.getStringSet(key, null).orEmpty()
    return RatingType.entries.filter { it.name in names && enabled(it) }.toSet()
  }

  private fun enabled(type: RatingType) =
    if (type == RatingType.MOVIE) settings.isMoviesEnabled else settings.isShowsEnabled

  private fun save(
    key: String,
    types: Set<RatingType>,
  ) {
    val previous = preferences.getStringSet(key, null).orEmpty()
    val updated = RatingType.entries.filter { if (enabled(it)) it in types else it.name in previous }
    preferences.edit { putStringSet(key, updated.map { it.name }.toSet()) }
  }
}
