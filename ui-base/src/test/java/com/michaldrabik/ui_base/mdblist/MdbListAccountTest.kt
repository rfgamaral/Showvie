package com.michaldrabik.ui_base.mdblist

import android.content.SharedPreferences
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.MdbListSyncSchedule
import com.michaldrabik.ui_model.Settings
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.Test

class MdbListAccountTest {
  private val session = mockk<MdbListSession>(relaxed = true)
  private val settings = mockk<SettingsRepository>(relaxUnitFun = true)
  private val preferences = mockk<SharedPreferences>(relaxed = true)
  private val work = mockk<WorkManager>(relaxed = true)
  private val account = MdbListAccount(session, settings, mockk(), work, mockk(), preferences)

  @Test
  fun `automatic import changes the schedule independently of instant upload`() =
    runBlocking {
      val initial = Settings.createInitial().copy(mdbListQuickSyncEnabled = true)
      coEvery { settings.load() } returns initial
      account.setAutomaticImport(true)
      coVerify { settings.update(initial.copy(mdbListSyncSchedule = MdbListSyncSchedule.AUTOMATIC)) }
      verify(exactly = 1) { work.enqueueUniquePeriodicWork(any(), any(), any()) }

      account.setAutomaticImport(false)
      coVerify { settings.update(initial.copy(mdbListSyncSchedule = MdbListSyncSchedule.OFF)) }
      verify(exactly = 3) { work.cancelUniqueWork(any()) }
    }

  @Test
  fun `returning to Showvie only queues a check for a connected account with automatic import on`() =
    runBlocking {
      val initial = Settings.createInitial()
      account.checkOnOpen()
      every { session.isAuthorized() } returns true
      coEvery { settings.load() } returns initial.copy(mdbListSyncSchedule = MdbListSyncSchedule.OFF)
      account.checkOnOpen()
      coEvery { settings.load() } returns initial.copy(mdbListSyncSchedule = MdbListSyncSchedule.AUTOMATIC)
      every { preferences.getLong(MdbListSyncWorker.LAST_OPEN_CHECK, 0) } returns System.currentTimeMillis()
      account.checkOnOpen()
      verify(exactly = 0) { work.enqueueUniqueWork(any(), any(), any<OneTimeWorkRequest>()) }

      every { preferences.getLong(MdbListSyncWorker.LAST_OPEN_CHECK, 0) } returns 0
      account.checkOnOpen()
      verify(exactly = 1) { work.enqueueUniqueWork(any(), ExistingWorkPolicy.KEEP, any<OneTimeWorkRequest>()) }
    }
}
