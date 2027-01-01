package com.michaldrabik.repository.settings

import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
import androidx.core.content.edit
import com.michaldrabik.common.Config.DEFAULT_COUNTRY
import com.michaldrabik.common.Config.DEFAULT_DATE_FORMAT
import com.michaldrabik.common.Config.DEFAULT_LANGUAGE
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.utilities.BooleanPreference
import com.michaldrabik.repository.utilities.EnumPreference
import com.michaldrabik.repository.utilities.IntPreference
import com.michaldrabik.repository.utilities.LongPreference
import com.michaldrabik.repository.utilities.StringPreference
import com.michaldrabik.ui_model.ProgressDateSelectionType
import com.michaldrabik.ui_model.ProgressDateSelectionType.ALWAYS_ASK
import com.michaldrabik.ui_model.ProgressNextEpisodeType
import com.michaldrabik.ui_model.ProgressNextEpisodeType.LAST_WATCHED
import com.michaldrabik.ui_model.ProgressType
import com.michaldrabik.ui_model.Settings
import com.michaldrabik.ui_model.WatchlistAddition
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
  val sorting: SettingsSortRepository,
  val filters: SettingsFiltersRepository,
  val widgets: SettingsWidgetsRepository,
  val viewMode: SettingsViewModeRepository,
  val spoilers: SettingsSpoilersRepository,
  private val dispatchers: CoroutineDispatchers,
  private val localSource: LocalDataSource,
  private val transactions: TransactionsProvider,
  private val mappers: Mappers,
  @Named("miscPreferences") private var preferences: SharedPreferences,
) {

  companion object Key {
    const val LANGUAGE = "KEY_LANGUAGE"
    private const val COUNTRY = "KEY_COUNTRY"
    private const val THEME = "KEY_THEME"
    private const val DATE_FORMAT = "KEY_DATE_FORMAT"
    private const val TRACKING_MODE = "TRACKING_MODE"
    private const val MOVIES_ENABLED = "KEY_MOVIES_ENABLED"
    private const val PROGRESS_PERCENT = "KEY_PROGRESS_PERCENT"
    private const val STREAMINGS_ENABLED = "KEY_STREAMINGS_ENABLED"
    private const val USER_ID = "KEY_USER_ID"
    private const val INSTALL_TIMESTAMP = "INSTALL_TIMESTAMP"
    private const val PROGRESS_UPCOMING_COLLAPSED = "PROGRESS_UPCOMING_COLLAPSED"
    private const val PROGRESS_UPCOMING_DAYS = "PROGRESS_UPCOMING_DAYS"
    private const val PROGRESS_ON_HOLD_COLLAPSED = "PROGRESS_ON_HOLD_COLLAPSED"
    private const val PROGRESS_LATER_COLLAPSED = "PROGRESS_LATER_COLLAPSED"
    private const val PROGRESS_NEXT_EPISODE_TYPE = "PROGRESS_NEXT_EPISODE_TYPE"
    private const val WATCHLIST_ADDITION = "WATCHLIST_ADDITION"
    private const val PROGRESS_DATE_SELECTION_TYPE = "PROGRESS_DATE_SELECTION_TYPE"
    private const val LOCALE_INITIALISED = "LOCALE_INITIALISED"
  }

  suspend fun isInitialized() =
    withContext(dispatchers.IO) {
      localSource.settings.getCount() > 0
    }

  suspend fun load(): Settings {
    val settingsDb = withContext(dispatchers.IO) {
      localSource.settings.getAll()
    }
    return settingsDb?.let { mappers.settings.fromDatabase(it) } ?: Settings.createInitial()
  }

  suspend fun update(settings: Settings) {
    withContext(dispatchers.IO) {
      transactions.withTransaction {
        val settingsDb = mappers.settings.toDatabase(settings)
        localSource.settings.upsert(settingsDb)
      }
    }
  }

  var installTimestamp by LongPreference(preferences, INSTALL_TIMESTAMP, 0L)
  var streamingsEnabled by BooleanPreference(preferences, STREAMINGS_ENABLED, true)
  var trackingMode: TrackingMode
    get() = preferences.getString(TRACKING_MODE, null)?.let(TrackingMode::valueOf)
      ?: if (preferences.getBoolean(MOVIES_ENABLED, true)) TrackingMode.SHOWS_FIRST else TrackingMode.SHOWS_ONLY
    set(value) = preferences.edit { putString(TRACKING_MODE, value.name) }

  val isMoviesEnabled get() = trackingMode != TrackingMode.SHOWS_ONLY
  val isShowsEnabled get() = trackingMode != TrackingMode.MOVIES_ONLY
  var language by StringPreference(preferences, LANGUAGE, DEFAULT_LANGUAGE)
  var country by StringPreference(preferences, COUNTRY, DEFAULT_COUNTRY)
  var theme by IntPreference(preferences, THEME, MODE_NIGHT_FOLLOW_SYSTEM)
  var dateFormat by StringPreference(preferences, DATE_FORMAT, DEFAULT_DATE_FORMAT)

  var progressUpcomingDays by LongPreference(preferences, PROGRESS_UPCOMING_DAYS, 30)
  var isProgressUpcomingCollapsed by BooleanPreference(preferences, PROGRESS_UPCOMING_COLLAPSED)
  var isProgressOnHoldCollapsed by BooleanPreference(preferences, PROGRESS_ON_HOLD_COLLAPSED)
  var isProgressLaterCollapsed by BooleanPreference(preferences, PROGRESS_LATER_COLLAPSED, true)
  var progressNextEpisodeType by EnumPreference(
    preferences,
    PROGRESS_NEXT_EPISODE_TYPE,
    LAST_WATCHED,
    ProgressNextEpisodeType::class.java,
  )
  var watchlistAddition by EnumPreference(
    preferences,
    WATCHLIST_ADDITION,
    WatchlistAddition.NO,
    WatchlistAddition::class.java,
  )

  var progressDateSelectionType by EnumPreference(
    preferences,
    PROGRESS_DATE_SELECTION_TYPE,
    ALWAYS_ASK,
    ProgressDateSelectionType::class.java,
  )
  var isLocaleInitialised by BooleanPreference(preferences, LOCALE_INITIALISED, false)

  var progressPercentType: ProgressType
    get() {
      val setting = preferences.getString(PROGRESS_PERCENT, ProgressType.AIRED.name) ?: ProgressType.AIRED.name
      return ProgressType.valueOf(setting)
    }
    set(value) = preferences.edit(true) { putString(PROGRESS_PERCENT, value.name) }

  val userId
    get() = when (val id = preferences.getString(USER_ID, null)) {
      null -> {
        val uuid = UUID.randomUUID().toString().take(13)
        preferences.edit().putString(USER_ID, uuid).apply()
        uuid
      }
      else -> {
        id
      }
    }

  suspend fun clearLanguageLogs() {
    with(localSource) {
      transactions.withTransaction {
        translationsShowsSyncLog.deleteAll()
        translationsMoviesSyncLog.deleteAll()
      }
    }
  }

  suspend fun clearUnusedTranslations(input: List<String>) {
    with(localSource) {
      transactions.withTransaction {
        showTranslations.deleteByLanguage(input)
        movieTranslations.deleteByLanguage(input)
        episodesTranslations.deleteByLanguage(input)
        people.deleteTranslations()
        movieImages.deleteAll()
        showImages.deleteAll()
      }
    }
  }
}
