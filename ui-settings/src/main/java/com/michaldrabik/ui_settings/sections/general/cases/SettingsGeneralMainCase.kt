package com.michaldrabik.ui_settings.sections.general.cases

import android.content.Context
import android.os.Build
import android.os.Build.VERSION_CODES.TIRAMISU
import androidx.appcompat.app.AppCompatDelegate
import com.michaldrabik.common.Config
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.data_local.sources.MovieCollectionsLocalDataSource
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.common.AppCountry
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_base.dates.AppDateFormat
import com.michaldrabik.ui_base.notifications.AnnouncementManager
import com.michaldrabik.ui_model.Settings
import com.michaldrabik.ui_settings.helpers.AppLanguage
import com.michaldrabik.ui_settings.helpers.AppTheme
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.withContext
import javax.inject.Inject

@ViewModelScoped
class SettingsGeneralMainCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val settingsRepository: SettingsRepository,
  private val collections: MovieCollectionsLocalDataSource,
  private val announcementManager: AnnouncementManager,
) {

  suspend fun getSettings(): Settings =
    withContext(dispatchers.IO) {
      settingsRepository.load()
    }

  suspend fun setRecentShowsAmount(amount: Int) {
    check(amount in Config.MY_SHOWS_RECENTS_OPTIONS)
    withContext(dispatchers.IO) {
      val settings = settingsRepository.load()
      settings.let {
        val new = it.copy(myRecentsAmount = amount)
        settingsRepository.update(new)
      }
    }
  }

  suspend fun enableSpecialSeasons(enable: Boolean) {
    val settings = settingsRepository.load()
    settings.let {
      val new = it.copy(specialSeasonsEnabled = enable)
      settingsRepository.update(new)
    }
  }

  fun getTrackingMode() = settingsRepository.trackingMode

  suspend fun setTrackingMode(mode: TrackingMode) {
    val previous = settingsRepository.trackingMode
    settingsRepository.trackingMode = mode
    if (previous.tabs.toSet() != mode.tabs.toSet()) {
      announcementManager.refreshShowsAnnouncements()
      announcementManager.refreshMoviesAnnouncements()
    }
  }

  fun isStreamingsEnabled() = settingsRepository.streamingsEnabled

  fun enableStreamings(enable: Boolean) {
    settingsRepository.run {
      streamingsEnabled = enable
    }
  }

  suspend fun getLanguage(): AppLanguage {
    val locale = AppCompatDelegate.getApplicationLocales()[0]
    val language = when {
      locale != null -> AppLanguage.fromLocale(locale) ?: AppLanguage.ENGLISH
      Build.VERSION.SDK_INT >= TIRAMISU && settingsRepository.isLocaleInitialised -> AppLanguage.deviceLanguage()
      else -> AppLanguage.fromCode(settingsRepository.language)
    }
    if (settingsRepository.language != language.code) {
      setLanguage(language)
    }
    return language
  }

  suspend fun setLanguage(language: AppLanguage) {
    settingsRepository.run {
      this.language = language.code
      clearLanguageLogs()
      val unused = AppLanguage.entries
        .filter { it.code != Config.DEFAULT_LANGUAGE && it != language }
        .map { it.code }
      clearUnusedTranslations(unused + "pt")
      collections.clearCollections()
    }
  }

  fun getCountry() = AppCountry.fromCode(settingsRepository.country)

  fun setCountry(country: AppCountry) {
    settingsRepository.country = country.code
  }

  fun getTheme() = AppTheme.fromCode(settingsRepository.theme)

  fun setTheme(theme: AppTheme) {
    settingsRepository.theme = theme.code
  }

  fun setDateFormat(
    format: AppDateFormat,
    context: Context,
  ) {
    settingsRepository.dateFormat = format.name
    (context.applicationContext as WidgetsProvider).run {
      requestShowsWidgetsUpdate()
      requestMoviesWidgetsUpdate()
    }
  }

  fun getDateFormat() = AppDateFormat.valueOf(settingsRepository.dateFormat)

  fun setTabletsColumns(columns: Int) {
    settingsRepository.viewMode.tabletGridSpanSize = columns
  }

  fun getTabletsColumns(): Int = settingsRepository.viewMode.tabletGridSpanSize
}
