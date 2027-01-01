package com.michaldrabik.showly2.ui.whatsnew

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject

class Changelog @Inject constructor(
  @ApplicationContext private val context: Context,
) {

  companion object {
    private const val UNRELEASED_TITLE = "## Unreleased"
    private val SECTION_START = Regex("(?m)^(?=## )")
    private val RELEASE_TITLE = Regex("""## (\d+)\.(\d+)\.(\d+) - (\d{4}-\d{2}-\d{2})""")

    fun parse(changelog: String): List<Release> =
      parseSections(changelog).mapNotNull { lines ->
        val title = RELEASE_TITLE.matchEntire(lines.firstOrNull().orEmpty()) ?: return@mapNotNull null
        val (major, minor, patch, date) = title.destructured
        Release(
          versionCode = major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt(),
          versionName = "$major.$minor.$patch",
          date = LocalDate.parse(date),
          notes = lines.drop(1),
        )
      }

    fun parseUnreleased(changelog: String): List<String> =
      parseSections(changelog)
        .firstOrNull { it.firstOrNull() == UNRELEASED_TITLE }
        .orEmpty()
        .drop(1)

    private fun parseSections(changelog: String): List<List<String>> =
      changelog.split(SECTION_START).map { section ->
        section.lines().map { it.trim() }.filter { it.isNotEmpty() }
      }
  }

  fun loadNewerThan(versionCode: Int): List<Release> = parse(read()).filter { it.versionCode > versionCode }

  fun loadLatest(): List<Release> = parse(read()).take(1)

  fun loadUnreleased(): List<String> = parseUnreleased(read())

  private fun read(): String =
    context.assets
      .open("CHANGELOG.md")
      .bufferedReader()
      .use { it.readText() }

  data class Release(
    val versionCode: Int,
    val versionName: String,
    val date: LocalDate,
    val notes: List<String>,
  )
}
