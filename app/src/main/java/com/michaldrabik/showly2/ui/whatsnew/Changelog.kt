package com.michaldrabik.showly2.ui.whatsnew

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject

class Changelog @Inject constructor(
  @ApplicationContext private val context: Context,
) {

  companion object {
    private val SECTION_START = Regex("(?m)^(?=## )")
    private val RELEASE_TITLE = Regex("""## (\d+)\.(\d+)\.(\d+) - (\d{4}-\d{2}-\d{2})""")

    fun parse(changelog: String): List<Release> =
      changelog.split(SECTION_START).mapNotNull { section ->
        val lines = section.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val title = RELEASE_TITLE.matchEntire(lines.firstOrNull().orEmpty()) ?: return@mapNotNull null
        val (major, minor, patch, date) = title.destructured
        Release(
          versionCode = major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt(),
          versionName = "$major.$minor.$patch",
          date = LocalDate.parse(date),
          notes = lines.drop(1),
        )
      }
  }

  fun loadNewerThan(versionCode: Int): List<Release> {
    val changelog = context.assets
      .open("CHANGELOG.md")
      .bufferedReader()
      .use { it.readText() }
    return parse(changelog).filter { it.versionCode > versionCode }
  }

  data class Release(
    val versionCode: Int,
    val versionName: String,
    val date: LocalDate,
    val notes: List<String>,
  )
}
