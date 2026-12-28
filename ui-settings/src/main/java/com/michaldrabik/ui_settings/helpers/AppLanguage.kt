package com.michaldrabik.ui_settings.helpers

import androidx.annotation.StringRes
import androidx.core.os.LocaleListCompat
import com.michaldrabik.ui_settings.R
import java.util.Locale

enum class AppLanguage(
  val code: String,
  @StringRes val displayName: Int,
) {
  ENGLISH("en", R.string.textLanguageEnglish),
  GERMAN("de", R.string.textLanguageGerman),
  FRENCH("fr", R.string.textLanguageFrench),
  DANISH("da", R.string.textLanguageDanish),
  ITALIAN("it", R.string.textLanguageItalian),
  SPANISH("es", R.string.textLanguageSpanish),
  PORTUGUESE_BRAZIL("pt-BR", R.string.textLanguagePortugalBrasil),
  PORTUGUESE_PORTUGAL("pt-PT", R.string.textLanguagePortugal),
  ROMANIAN("ro", R.string.textLanguageRomanian),
  POLISH("pl", R.string.textLanguagePolish),
  RUSSIAN("ru", R.string.textLanguageRussian),
  UKRAINIAN("uk", R.string.textLanguageUkrainian),
  FINNISH("fi", R.string.textLanguageFinnish),
  TURKISH("tr", R.string.textLanguageTurkish),
  ARABIC("ar", R.string.textLanguageArabic),
  CHINESE("zh", R.string.textLanguageChinese),
  ;

  companion object {
    fun deviceLanguage(): AppLanguage {
      val locales = LocaleListCompat.getAdjustedDefault()
      for (index in 0 until locales.size()) {
        val locale = locales[index] ?: continue
        fromLocale(locale)?.let { return it }
      }
      return ENGLISH
    }

    fun fromLocale(locale: Locale): AppLanguage? {
      if (locale.language == "pt") {
        return if (locale.country == "PT") PORTUGUESE_PORTUGAL else PORTUGUESE_BRAZIL
      }
      return entries.firstOrNull { it.code == locale.language }
    }

    fun fromCode(code: String) = fromLocale(Locale.forLanguageTag(code)) ?: ENGLISH
  }
}
