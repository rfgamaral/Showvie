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

  private fun load(key: String): Set<RatingType> {
    val names = preferences.getStringSet(key, null).orEmpty()
    return RatingType.entries.filter { it.name in names }.toSet()
  }

  private fun save(
    key: String,
    types: Set<RatingType>,
  ) = preferences.edit { putStringSet(key, types.map { it.name }.toSet()) }
}
