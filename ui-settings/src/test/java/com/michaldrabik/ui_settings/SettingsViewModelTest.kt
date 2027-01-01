package com.michaldrabik.ui_settings

import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common_test.MainDispatcherRule
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

  @get:Rule
  val mainDispatcherRule = MainDispatcherRule()

  private val editor = mockk<SharedPreferences.Editor>(relaxed = true)
  private val preferences = mockk<SharedPreferences> {
    every { edit() } returns editor
  }

  @Test
  fun `Should show Developer section at first only in development builds`() =
    runTest {
      every { preferences.getBoolean("DEVELOPER_VISIBLE", any()) } answers { secondArg() }

      listOf(true, false).forEach { isDevelopment ->
        val viewModel = SettingsViewModel(preferences, isDevelopment)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        assertThat(viewModel.uiState.value.isDeveloperVisible).isEqualTo(isDevelopment)
      }
    }

  @Test
  fun `Should show and save Developer section on the seventh version click`() =
    runTest {
      every { preferences.getBoolean("DEVELOPER_VISIBLE", any()) } returns false
      val viewModel = SettingsViewModel(preferences, isDevelopment = false)
      backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

      val clicksLeft = List(6) { viewModel.onVersionClick() }

      assertThat(clicksLeft).containsExactly(6, 5, 4, 3, 2, 1).inOrder()
      assertThat(viewModel.uiState.value.isDeveloperVisible).isFalse()
      verify(exactly = 0) { editor.putBoolean(any(), any()) }

      assertThat(viewModel.onVersionClick()).isEqualTo(0)
      assertThat(viewModel.uiState.value.isDeveloperVisible).isTrue()
      verify(exactly = 1) { editor.putBoolean("DEVELOPER_VISIBLE", true) }
    }

  @Test
  fun `Should hide and save Developer section and need all clicks to show it again`() =
    runTest {
      every { preferences.getBoolean("DEVELOPER_VISIBLE", any()) } returns true
      val viewModel = SettingsViewModel(preferences, isDevelopment = false)
      backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

      viewModel.onVersionClick()
      viewModel.hideDeveloper()

      assertThat(viewModel.uiState.value.isDeveloperVisible).isFalse()
      verify(exactly = 1) { editor.putBoolean("DEVELOPER_VISIBLE", false) }
      assertThat(viewModel.onVersionClick()).isEqualTo(6)
    }
}
