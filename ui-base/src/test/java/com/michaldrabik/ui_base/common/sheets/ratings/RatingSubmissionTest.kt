package com.michaldrabik.ui_base.common.sheets.ratings

import com.michaldrabik.repository.CommentsRepository
import com.michaldrabik.repository.RatingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.RatingRemindersChanged
import com.michaldrabik.ui_base.events.ReloadData
import com.michaldrabik.ui_base.mdblist.MdbListRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException

class RatingSubmissionTest {
  @Test
  fun `scores save before sync finishes and screens refresh if a comment fails`() {
    val lock = Mutex(locked = true)
    val prompt = RatingPrompt(RatingType.MOVIE, IdTmdb(42), "Movie")
    val item = RatingsListItem(prompt, rating = 8.5F, comment = "Great")
    val scores = mapOf(prompt to item.rating)
    val ratings = mockk<RatingsRepository>()
    val comments = mockk<CommentsRepository>()
    val remote = mockk<MdbListRatings>(relaxUnitFun = true)
    val events = mockk<EventsManager>(relaxUnitFun = true)
    val submission = RatingSubmission(
      ratings = ratings,
      comments = comments,
      account = mockk { every { syncLock } returns lock },
      session = mockk(relaxed = true),
      remoteRatings = remote,
      network = mockk { every { isOnline() } returns true },
      workManager = mockk(),
      events = events,
    )
    coEvery { ratings.setRatings(scores) } returns true
    coEvery { ratings.canUpload() } returns true
    coEvery { comments.postComment("movie", prompt.id, item.comment, false) } throws IOException()

    mockkObject(QuickSyncWorker.Companion) {
      every { QuickSyncWorker.schedule(any()) } just Runs
      runBlocking {
        val saving = async(start = CoroutineStart.UNDISPATCHED) { submission.save(listOf(item)) }
        coVerifyOrder {
          ratings.setRatings(scores)
          QuickSyncWorker.schedule(any())
          events.sendEvent(RatingRemindersChanged(listOf(prompt)))
        }
        coVerify(exactly = 0) { remote.uploadForComments(any()) }
        lock.unlock()
        assertFalse(saving.await())
        coVerifyOrder {
          remote.uploadForComments(scores)
          comments.postComment("movie", prompt.id, item.comment, false)
          events.sendEvent(ReloadData)
        }
      }
    }
  }
}
