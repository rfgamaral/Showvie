package com.michaldrabik.ui_settings.sections.mdblist

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common_test.MainDispatcherRule
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.mdblist.MdbListStatus
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.mdblist.UploadReview
import com.michaldrabik.ui_model.Settings
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

class SettingsMdbListViewModelTest {

  @get:Rule
  val mainDispatcherRule = MainDispatcherRule()

  @Test
  fun `Should offer existing data for upload only while nothing else is in the way`() {
    val ready = MdbListStatus(
      isConnected = true,
      isOnline = true,
      sync = null,
      lastSync = "9:41",
      limitedUntil = null,
      isFailed = false,
      isUploadChanged = false,
      hasPendingUploads = false,
    )
    val status = MutableStateFlow(ready)
    val review = mockk<UploadReview>()
    val settings = mockk<SettingsRepository> { coEvery { load() } returns Settings.createInitial() }
    val uploads = mockk<MdbListUploads> { coEvery { review() } returns review }
    val viewModel = SettingsMdbListViewModel(
      settings = settings,
      session = mockk(relaxed = true),
      account = mockk(),
      syncStatus = mockk { every { this@mockk.status } returns status },
      uploads = uploads,
      events = mockk { every { events } returns MutableSharedFlow() },
    )
    viewModel.loadSettings()
    assertThat(viewModel.uiState.value.review).isEqualTo(review)

    listOf(
      ready.copy(isConnected = false),
      ready.copy(isOnline = false),
      ready.copy(sync = MdbListStatus.Sync(isUpload = true)),
      ready.copy(lastSync = null),
      ready.copy(limitedUntil = "9:45"),
      ready.copy(hasPendingUploads = true),
    ).forEach {
      status.value = it
      assertThat(viewModel.uiState.value.review).isNull()
    }

    status.value = ready
    assertThat(viewModel.uiState.value.review).isEqualTo(review)
  }
}
