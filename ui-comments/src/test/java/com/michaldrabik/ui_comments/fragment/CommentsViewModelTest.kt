package com.michaldrabik.ui_comments.fragment

import com.michaldrabik.common_test.MainDispatcherRule
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.DiscussionPost
import com.michaldrabik.repository.CommentsRepository
import com.michaldrabik.repository.mappers.CommentMapper
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_model.IdTmdb
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.format.DateTimeFormatter

class CommentsViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val api = mockk<MdbListApi>()
  private val session = mockk<MdbListSession>()
  private val dates = mockk<DateFormatProvider>()
  private val repository = CommentsRepository(api, session, CommentMapper())

  init {
    every { dates.loadFullHourFormat() } returns DateTimeFormatter.ISO_DATE_TIME
  }

  @Test
  fun `a disconnected account never requests a discussion`() {
    every { session.isAuthorized() } returns false
    val model = CommentsViewModel(repository, session, dates)

    model.loadComments("episode", IdTmdb(42))

    coVerify(exactly = 0) { api.discussion(any(), any()) }
  }

  @Test
  fun `a reply and its parent can share an ID and only owned posts can be removed`() =
    runTest {
      every { session.isAuthorized() } returns true
      val model = CommentsViewModel(repository, session, dates)
      val thread = DiscussionPost(
        id = 5,
        comment_id = null,
        user = DiscussionPost.Author("reader", null),
        content = "Question",
        spoiler = false,
        user_rating = 7F,
        reply_count = 1,
        created_at = "2026-03-22T00:00:00Z",
        updated_at = null,
        is_owner = false,
      )
      val reply = thread.copy(comment_id = 5, content = "Answer", spoiler = true, reply_count = 0, is_owner = true)
      coEvery { api.discussion("episode", 42) } returns listOf(thread)
      coEvery { api.replies(5) } returns listOf(reply)
      coEvery { api.postReply(5, 5, "Another", false) } returns reply.copy(id = 6, content = "Another", spoiler = false)
      coEvery { api.deleteComment(5, true) } returns Unit

      fun comments() = requireNotNull(model.uiState.value.comments)
      model.loadComments("episode", IdTmdb(42))
      model.loadCommentReplies(comments().single())
      assertTrue(comments().last().hasSpoilers())
      val added = repository.postReply(comments().last(), "Another", false)
      model.addNewComment(added)
      model.addNewComment(added)
      assertEquals(2L, comments().first().replies)
      model.deleteComment(comments().first())
      model.deleteComment(comments()[1])

      assertEquals(listOf("Question", "Another"), comments().map { it.comment })
      assertEquals(1L, comments().first().replies)
      coVerify(exactly = 0) { api.deleteComment(5, false) }
      coVerify(exactly = 1) { api.deleteComment(5, true) }
    }
}
