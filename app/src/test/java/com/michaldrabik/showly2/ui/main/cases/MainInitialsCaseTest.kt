package com.michaldrabik.showly2.ui.main.cases

import BaseMockTest
import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.showly2.BuildConfig
import com.michaldrabik.showly2.ui.whatsnew.Changelog
import io.mockk.Runs
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.junit.Before
import org.junit.Test

class MainInitialsCaseTest : BaseMockTest() {

  companion object {
    private const val VERSION = BuildConfig.VERSION_CODE
    private const val PREVIOUS_VERSION = VERSION - 1
  }

  @MockK
  lateinit var changelog: Changelog

  @MockK
  lateinit var sharedPreferences: SharedPreferences

  @MockK
  lateinit var sharedPreferencesEditor: SharedPreferences.Editor

  private lateinit var SUT: MainInitialsCase

  @Before
  override fun setUp() {
    super.setUp()
    every { sharedPreferencesEditor.apply() } just Runs
    every { sharedPreferencesEditor.putInt(any(), any()) } returns sharedPreferencesEditor
    every { sharedPreferences.edit() } returns sharedPreferencesEditor
    every { changelog.loadNewerThan(any()) } returns listOf(mockk())

    SUT = createCase(isDevelopment = false)
  }

  @Test
  fun `Should show what's new since the last seen version after an update`() {
    setLastSeenVersion(PREVIOUS_VERSION)

    assertThat(SUT.checkWhatsNew(isInitialRun = false)).isEqualTo(PREVIOUS_VERSION)
    verify { sharedPreferencesEditor.putInt("APP_VERSION", VERSION) }
  }

  @Test
  fun `Should not show what's new again when the version hasn't changed`() {
    setLastSeenVersion(VERSION)

    assertThat(SUT.checkWhatsNew(isInitialRun = false)).isNull()
    verify(exactly = 0) { sharedPreferences.edit() }
  }

  @Test
  fun `Should not show what's new after a first install`() {
    setLastSeenVersion(0)

    assertThat(SUT.checkWhatsNew(isInitialRun = true)).isNull()
    verify { sharedPreferencesEditor.putInt("APP_VERSION", VERSION) }
  }

  @Test
  fun `Should not show what's new after going back to an older version`() {
    setLastSeenVersion(VERSION + 100)

    assertThat(SUT.checkWhatsNew(isInitialRun = false)).isNull()
    verify { sharedPreferencesEditor.putInt("APP_VERSION", VERSION) }
  }

  @Test
  fun `Should not show what's new when there are no newer notes`() {
    setLastSeenVersion(PREVIOUS_VERSION)
    every { changelog.loadNewerThan(any()) } returns emptyList()

    assertThat(SUT.checkWhatsNew(isInitialRun = false)).isNull()
  }

  @Test
  fun `Should not show what's new in development builds`() {
    setLastSeenVersion(PREVIOUS_VERSION)

    assertThat(createCase(isDevelopment = true).checkWhatsNew(isInitialRun = false)).isNull()
  }

  private fun createCase(isDevelopment: Boolean) =
    MainInitialsCase(mockk(), mockk(), changelog, sharedPreferences, isDevelopment)

  private fun setLastSeenVersion(version: Int) {
    every { sharedPreferences.getInt("APP_VERSION", any()) } returns version
  }
}
