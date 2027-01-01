package com.michaldrabik.showly2.ui.main.cases

import android.content.Context
import android.content.SharedPreferences
import android.telephony.TelephonyManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.showly2.BuildConfig
import com.michaldrabik.showly2.ui.whatsnew.Changelog
import com.michaldrabik.ui_base.common.AppCountry
import com.michaldrabik.ui_base.utilities.extensions.withApiAtLeast
import com.michaldrabik.ui_settings.helpers.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Named

@ViewModelScoped
class MainInitialsCase @Inject constructor(
  @ApplicationContext private val context: Context,
  private val settingsRepository: SettingsRepository,
  private val changelog: Changelog,
  @Named("miscPreferences") private var miscPreferences: SharedPreferences,
  @Named("isDevelopment") private val isDevelopment: Boolean,
) {

  suspend fun setInitialRun(value: Boolean) {
    val settings = settingsRepository.load()
    settings.let {
      settingsRepository.update(it.copy(isInitialRun = value))
    }
  }

  suspend fun isInitialRun(): Boolean {
    val settings = settingsRepository.load()
    return settings.isInitialRun
  }

  fun setInitialCountry() {
    var country = (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.simCountryIso
    if (country == null) {
      val locale = LocaleListCompat.getAdjustedDefault()
      country = if (locale.size() > 1) {
        locale.get(1)?.country
      } else {
        locale.get(0)?.country
      }
    }
    if (!country.isNullOrBlank()) {
      AppCountry.values().forEach { appCountry ->
        if (appCountry.code.equals(country, ignoreCase = true)) {
          settingsRepository.country = appCountry.code
          return
        }
      }
    }
  }

  suspend fun setInitialNotifications() {
    withApiAtLeast(33) {
      val settings = settingsRepository.load()
      settings.let {
        settingsRepository.update(it.copy(episodesNotificationsEnabled = false))
      }
    }
  }

  fun setLanguage(appLanguage: AppLanguage) {
    settingsRepository.language = appLanguage.code
    val locales = LocaleListCompat.forLanguageTags(appLanguage.code)
    AppCompatDelegate.setApplicationLocales(locales)
  }

  fun checkInitialLanguage() = AppLanguage.deviceLanguage()

  fun checkWhatsNew(isInitialRun: Boolean): Int? {
    if (isDevelopment) return null

    val key = "APP_VERSION"
    val version = BuildConfig.VERSION_CODE
    val lastSeen = miscPreferences.getInt(key, 0)

    if (version == lastSeen) return null

    miscPreferences.edit { putInt(key, version) }

    if (isInitialRun || lastSeen == 0 || lastSeen > version) return null
    return lastSeen.takeIf { changelog.loadNewerThan(it).isNotEmpty() }
  }

  fun saveInstallTimestamp() {
    if (settingsRepository.installTimestamp == 0L) {
      settingsRepository.installTimestamp = nowUtcMillis()
      Timber.d("Installation timestamp saved: ${nowUtc()}")
    }
  }
}
