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
    private const val PREVIOUS_MINOR_VERSION = VERSION - 100
    private const val OTHER_PATCH_VERSION = VERSION / 100 * 100 + 99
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

    SUT = MainInitialsCase(mockk(), mockk(), changelog, sharedPreferences)
  }

  @Test
  fun `Should show what's new since the last seen version after a minor update`() {
    setLastSeenVersion(PREVIOUS_MINOR_VERSION)

    assertThat(SUT.checkWhatsNew(isInitialRun = false)).isEqualTo(PREVIOUS_MINOR_VERSION)
    verify { sharedPreferencesEditor.putInt("APP_VERSION", VERSION) }
  }

  @Test
  fun `Should keep the last seen version after a patch update so its notes show later`() {
    setLastSeenVersion(OTHER_PATCH_VERSION)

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
    setLastSeenVersion(PREVIOUS_MINOR_VERSION)
    every { changelog.loadNewerThan(any()) } returns emptyList()

    assertThat(SUT.checkWhatsNew(isInitialRun = false)).isNull()
  }

  private fun setLastSeenVersion(version: Int) {
    every { sharedPreferences.getInt("APP_VERSION", any()) } returns version
  }
}
