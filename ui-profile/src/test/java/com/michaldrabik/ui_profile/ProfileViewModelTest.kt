package com.michaldrabik.ui_profile

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common_test.MainDispatcherRule
import com.michaldrabik.data_remote.mdblist.MdbListSession.Account
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.mdblist.UploadReview
import com.michaldrabik.ui_profile.cases.ProfileMdbListCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class ProfileViewModelTest {

  @get:Rule
  val mainDispatcherRule = MainDispatcherRule()

  private val account = MutableStateFlow<Account?>(Account("first", "First", null))
  private val mdbListCase = mockk<ProfileMdbListCase>()
  private val uploads = mockk<MdbListUploads>()
  private val workManager = mockk<WorkManager>(relaxed = true)
  private val viewModel by lazy {
    ProfileViewModel(
      mdbListCase = mdbListCase,
      syncStatus = mockk { every { status } returns emptyFlow() },
      uploads = uploads,
      workManager = workManager,
      session = mockk { every { account } returns this@ProfileViewModelTest.account },
    )
  }

  @Test
  fun `Should show only the profile of the connected account`() {
    val first = mockk<Profile>()
    every { mdbListCase.loadProfile("first") } returns flowOf(first)
    every { mdbListCase.loadProfile("second") } returns flowOf(null)
    viewModel.load()
    assertThat(viewModel.uiState.value.profile).isEqualTo(first)

    account.value = Account("second", "Second", null)
    assertThat(viewModel.uiState.value.profile).isNull()

    account.value = Account("first", "First", null)
    assertThat(viewModel.uiState.value.profile).isEqualTo(first)

    account.value = null
    assertThat(viewModel.uiState.value).isEqualTo(ProfileUiState())
  }

  @Test
  fun `Should request the profile every time it opens`() {
    every { mdbListCase.loadProfile("first") } returns flowOf(null)

    viewModel.load()
    viewModel.load()

    verify(exactly = 2) { mdbListCase.loadProfile("first") }
  }

  @Test
  fun `Should review a changed upload or sync when nothing is left to upload`() =
    runTest {
      val review = mockk<UploadReview>()
      coEvery { uploads.review() } returnsMany listOf(review, null)

      viewModel.reviewUpload()
      assertThat(viewModel.eventFlow.first()).isEqualTo(ProfileUiEvent.ReviewUpload(review))
      verify(exactly = 0) { workManager.enqueueUniqueWork(any(), any(), any<OneTimeWorkRequest>()) }

      viewModel.reviewUpload()
      verify(exactly = 1) {
        workManager.enqueueUniqueWork(any(), any<ExistingWorkPolicy>(), any<OneTimeWorkRequest>())
      }
    }

  @Test
  fun `Should show only a backdrop pinned on MDBList`() {
    val user = Profile.User("first", null, null, null)

    fun backdrop(
      mode: String?,
      url: String?,
    ) = ProfileUiState(profile = Profile(user, Profile.Background(mode, url))).backdrop

    assertThat(backdrop("pinned", "https://example.com/image.jpg")).isEqualTo("https://example.com/image.jpg")
    assertThat(backdrop("pinned", "http://example.com/image.jpg")).isNull()
    assertThat(backdrop("pinned", null)).isNull()
    assertThat(backdrop("off", "https://example.com/image.jpg")).isNull()
    assertThat(ProfileUiState().backdrop).isNull()
  }
}
