package com.michaldrabik.ui_base.mdblist

import android.content.SharedPreferences
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.events.Event
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class MdbListSyncStatusTest {
  private val account = MutableStateFlow<MdbListSession.Account?>(null)
  private val events = MutableSharedFlow<Event>()
  private val preferences = mockk<SharedPreferences>()
  private val uploads = mockk<MdbListUploads>()
  private val session = mockk<MdbListSession>()
  private val syncStatus by lazy {
    MdbListSyncStatus(
      session = session,
      uploads = uploads,
      dateFormatProvider = mockk { every { loadTimeFormat() } returns DateTimeFormatter.ISO_LOCAL_TIME },
      preferences = preferences,
      network = mockk { every { status } returns MutableStateFlow(true) },
      events = mockk { every { events } returns this@MdbListSyncStatusTest.events },
    )
  }

  init {
    every { session.account } returns account
    every { session.isRateLimited } returns false
    every { preferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0) } returns 0
    every { preferences.getString(MdbListSyncWorker.LAST_FAILED, null) } returns MdbListSyncWorker.FAILED
    coEvery { uploads.hasPendingUploads() } returns true
  }

  @Test
  fun `status follows the account and what the last sync left behind`() =
    runTest(UnconfinedTestDispatcher()) {
      val result = mutableListOf<MdbListStatus>()
      backgroundScope.launch { syncStatus.status.toList(result) }
      assertFalse(result.last().isConnected)

      account.value = MdbListSession.Account("tester", "Tester", null)
      with(result.last()) {
        assertTrue(isConnected && isOnline && isFailed && hasPendingUploads)
        assertNull(lastSync)
      }

      every { preferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0) } returns System.currentTimeMillis()
      every { preferences.getString(MdbListSyncWorker.LAST_FAILED, null) } returns null
      coEvery { uploads.hasPendingUploads() } returns false
      events.emit(MdbListSyncSuccess)
      with(result.last()) {
        assertFalse(isFailed || hasPendingUploads)
        assertNotNull(lastSync)
      }
    }

  @Test
  fun `a request limit goes away by itself once it ends`() =
    runTest(UnconfinedTestDispatcher()) {
      every { session.isRateLimited } returns true
      every { session.retryAt } returns System.currentTimeMillis() / 1000 + 90
      val result = mutableListOf<MdbListStatus>()
      backgroundScope.launch { syncStatus.status.toList(result) }
      assertNotNull(result.single().limitedUntil)

      testScheduler.advanceTimeBy(91_000)
      assertEquals(listOf(false, true), result.map { it.limitedUntil == null })
    }
}
