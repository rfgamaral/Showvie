package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.data_remote.mdblist.model.Activities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPolicyTest {
  @Test
  fun `larger request budgets allow more frequent sync up to the WorkManager minimum`() {
    val periods = listOf(1000L, 10000L, 100000L).map(SyncPolicy::intervalMinutes)
    assertTrue(periods.zipWithNext().all { (lower, higher) -> lower > higher })
    assertEquals(15L, periods.last())
  }

  @Test
  fun `automatic checks wait for the account budget and server retry time`() {
    assertFalse(SyncPolicy.shouldCheck(5000, 0, 1000, 100, 8, 0))
    assertFalse(SyncPolicy.shouldCheck(5000, 0, 1000, 1000, 8, 6))
    assertTrue(SyncPolicy.shouldCheck(8000, 0, 1000, 0, 8, 6))
    assertFalse(SyncPolicy.shouldCheck(8000, 5000, 1000, 1000, 8, 6))
  }

  @Test
  fun `opening the app can refresh after five minutes while honoring the account budget`() {
    assertTrue(SyncPolicy.shouldCheck(1, 0, 1000, 900, 600, 0, foreground = true))
    assertFalse(SyncPolicy.shouldCheck(300999, 1000, 1000, 900, 600, 0, foreground = true))
    assertTrue(SyncPolicy.shouldCheck(301000, 1000, 1000, 900, 600, 0, foreground = true))
    assertFalse(SyncPolicy.shouldCheck(301000, 1000, 1000, 900, 600, 0))
    assertFalse(SyncPolicy.shouldCheck(301000, 1000, 1000, 100, 600, 0, foreground = true))
    assertFalse(SyncPolicy.shouldCheck(301000, 1000, 1000, 900, 600, 400, foreground = true))
  }

  @Test
  fun `a daily snapshot catches changes that did not advance an activity timestamp`() {
    assertTrue(SyncPolicy.refreshAll(1, 0))
    assertFalse(SyncPolicy.refreshAll(86400000, 1))
    assertTrue(SyncPolicy.refreshAll(86400001, 1))
    assertTrue(SyncPolicy.refreshAll(5, 6))
  }

  @Test
  fun `a removal in the journal invalidates history and ratings but leaves lists alone`() {
    val activity = Activities(null, null, null, null, null, null, null, null)
    val previous = SyncPolicy.versions(activity)
    val updated = SyncPolicy.versions(activity.copy(journal_at = "2026-02-01T10:00:00Z"))
    assertEquals(setOf("history", "ratings"), updated.filter { (key, time) -> previous[key] != time }.keys)
  }
}
