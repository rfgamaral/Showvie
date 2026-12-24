package com.michaldrabik.repository

import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.mappers.UserRatingsMapper
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Settings
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingsRepositoryTest {
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val session = mockk<MdbListSession>()
  private val settings = mockk<SettingsRepository>()
  private val transactions = mockk<TransactionsProvider>()
  private val repository =
    RatingsRepository(mockk(), mockk(), local, session, settings, transactions, UserRatingsMapper())
  private val ratings = local.ratings
  private val queue = local.mdbListSyncQueue

  init {
    coEvery { transactions.withTransaction<Unit>(any()) } coAnswers { firstArg<suspend () -> Unit>().invoke() }
  }

  @Test
  fun `a local rating replaces any pending upload without scheduling another one`() =
    runBlocking {
      every { session.isAuthorized() } returnsMany listOf(false, true)
      coEvery { settings.load() } returns Settings.createInitial().copy(mdbListQuickSyncEnabled = false)

      assertFalse(repository.setRating(IdTmdb(42), "movie", 7.5F, null, null, null))
      assertFalse(repository.setRating(IdTmdb(42), "movie", 8.5F, null, null, null))

      coVerify(exactly = 2) { ratings.replace(any()) }
      coVerify(exactly = 2) { queue.deleteAll(listOf(42L), Type.RATE_MOVIE) }
      coVerify(exactly = 0) { queue.insert(any()) }
    }

  @Test
  fun `clearing a season rating queues its parent show and number without a network request`() =
    runBlocking {
      every { session.isAuthorized() } returns true
      coEvery { settings.load() } returns Settings.createInitial().copy(mdbListQuickSyncEnabled = true)

      assertTrue(repository.setRating(IdTmdb(42), "season", null, IdTmdb(10), 3, null))

      coVerify { ratings.deleteByType(42, "season") }
      coVerify {
        queue.insert(
          match {
            val change = it.single()
            change.remove &&
              change.type == Type.RATE_SEASON &&
              change.rating?.idShowTmdb == 10L &&
              change.rating?.seasonNumber == 3
          },
        )
      }
    }
}
