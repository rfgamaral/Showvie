package com.michaldrabik.ui_mdblist_sync

import BaseMockTest
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.R.string
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncProgress
import com.michaldrabik.ui_base.events.MdbListSyncStart
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.mdblist.UploadReview
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import io.mockk.coEvery
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("EXPERIMENTAL_API_USAGE")
class MdbListSyncViewModelTest : BaseMockTest() {

  @RelaxedMockK lateinit var workManager: WorkManager
  @MockK lateinit var networkPreferences: SharedPreferences
  @MockK lateinit var uploads: MdbListUploads
  @MockK lateinit var network: NetworkStatusProvider
  @MockK lateinit var session: MdbListSession
  @MockK lateinit var eventsManager: EventsManager
  @MockK lateinit var dateFormatProvider: DateFormatProvider

  private lateinit var SUT: MdbListSyncViewModel

  private val stateResult = mutableListOf<MdbListSyncUiState>()
  private val messagesResult = mutableListOf<MessageEvent>()

  @Before
  override fun setUp() {
    super.setUp()

    coEvery { workManager.getWorkInfosByTagFlow(any()) } returns kotlinx.coroutines.flow.emptyFlow()
    coEvery { eventsManager.events } returns MutableSharedFlow()

    coEvery { network.status } returns MutableStateFlow(true)
    coEvery { networkPreferences.getString(any(), null) } returns null
    coEvery { networkPreferences.getLong(any(), 0) } returns 0
    coEvery { uploads.hasPendingUploads() } returns false
    coEvery { uploads.review() } returns null

    SUT = MdbListSyncViewModel(
      networkPreferences,
      session,
      workManager,
      dateFormatProvider,
      eventsManager,
      uploads,
      network,
    )
  }

  @After
  fun tearDown() {
    stateResult.clear()
    messagesResult.clear()
    SUT.viewModelScope.cancel()
  }

  @Test
  internal fun `Should invalidate properly`() =
    runTest {
      val job = launch(UnconfinedTestDispatcher()) { SUT.uiState.toList(stateResult) }
      val job2 = launch(UnconfinedTestDispatcher()) { SUT.messageFlow.toList(messagesResult) }

      coEvery { session.isAuthorized() } returns true
      coEvery { dateFormatProvider.loadFullHourFormat() } returns DateTimeFormatter.ISO_DATE

      SUT.invalidate()

      assertThat(stateResult.last().isAuthorized).isTrue()
      assertThat(stateResult.last().dateFormat).isEqualTo(DateTimeFormatter.ISO_DATE)
      assertThat(stateResult.last().lastMdbListSyncTimestamp).isEqualTo(0L)

      job.cancel()
      job2.cancel()
    }

  @Test
  internal fun `Existing data is offered for review after queued changes finish syncing`() =
    runTest {
      val review = mockk<UploadReview>()
      coEvery { session.isAuthorized() } returns true
      coEvery { dateFormatProvider.loadFullHourFormat() } returns DateTimeFormatter.ISO_DATE
      coEvery { uploads.hasPendingUploads() } returnsMany listOf(true, false)
      coEvery { uploads.review() } returns review

      SUT.invalidate()
      assertThat(SUT.uiState.value.pending).isTrue()
      assertThat(SUT.uiState.value.review).isNull()

      SUT.handleEvent(MdbListSyncSuccess)
      assertThat(SUT.uiState.value.pending).isFalse()
      assertThat(SUT.uiState.value.review).isEqualTo(review)
    }

  @Test
  internal fun `Should handle MdbListSyncStart event`() =
    runTest {
      val job = launch(UnconfinedTestDispatcher()) { SUT.uiState.toList(stateResult) }
      val job2 = launch(UnconfinedTestDispatcher()) { SUT.messageFlow.toList(messagesResult) }

      SUT.handleEvent(MdbListSyncStart)

      assertThat(stateResult.last().isProgress).isTrue()
      assertThat(stateResult.last().progressStatus).isEqualTo("")
      assertThat(messagesResult.last().consume()).isEqualTo(R.string.textMdbListSyncStarted)

      job.cancel()
      job2.cancel()
    }

  @Test
  internal fun `Should handle MdbListSyncProgress event`() =
    runTest {
      val job = launch(UnconfinedTestDispatcher()) { SUT.uiState.toList(stateResult) }
      val job2 = launch(UnconfinedTestDispatcher()) { SUT.messageFlow.toList(messagesResult) }

      SUT.handleEvent(MdbListSyncProgress("test"))

      assertThat(stateResult.last().isProgress).isTrue()
      assertThat(stateResult.last().progressStatus).isEqualTo("test")
      assertThat(messagesResult).isEmpty()

      job.cancel()
      job2.cancel()
    }

  @Test
  internal fun `Should handle MdbListSyncSuccess event`() =
    runTest {
      val job = launch(UnconfinedTestDispatcher()) { SUT.uiState.toList(stateResult) }
      val job2 = launch(UnconfinedTestDispatcher()) { SUT.messageFlow.toList(messagesResult) }

      SUT.handleEvent(MdbListSyncSuccess)

      assertThat(stateResult.last().isProgress).isFalse()
      assertThat(stateResult.last().progressStatus).isEqualTo("")
      assertThat(messagesResult.last().consume()).isEqualTo(string.textMdbListSyncComplete)

      job.cancel()
      job2.cancel()
    }

  @Test
  internal fun `Should handle MdbListSyncError event`() =
    runTest {
      val job = launch(UnconfinedTestDispatcher()) { SUT.uiState.toList(stateResult) }
      val job2 = launch(UnconfinedTestDispatcher()) { SUT.messageFlow.toList(messagesResult) }

      coEvery { session.isRateLimited } returns false
      SUT.handleEvent(MdbListSyncError)

      assertThat(stateResult.last().isProgress).isFalse()
      assertThat(stateResult.last().progressStatus).isEqualTo("")
      assertThat(messagesResult.last().consume()).isEqualTo(string.textMdbListSyncError)

      coEvery { session.isRateLimited } returns true
      SUT.handleEvent(MdbListSyncError)
      assertThat(messagesResult.last().consume()).isEqualTo(string.errorMdbListRequestLimit)

      job.cancel()
      job2.cancel()
    }

  @Test
  internal fun `Should handle MdbListSyncAuthError event`() =
    runTest {
      val job = launch(UnconfinedTestDispatcher()) { SUT.uiState.toList(stateResult) }
      val job2 = launch(UnconfinedTestDispatcher()) { SUT.messageFlow.toList(messagesResult) }

      SUT.handleEvent(MdbListSyncAuthError)

      assertThat(stateResult.last().isProgress).isFalse()
      assertThat(stateResult.last().progressStatus).isEqualTo("")
      assertThat(messagesResult.last().consume()).isEqualTo(string.errorMdbListAuthorization)

      job.cancel()
      job2.cancel()
    }
}
