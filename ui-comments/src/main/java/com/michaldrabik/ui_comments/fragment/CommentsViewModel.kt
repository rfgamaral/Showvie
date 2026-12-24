package com.michaldrabik.ui_comments.fragment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.CommentsRepository
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_comments.R
import com.michaldrabik.ui_model.Comment
import com.michaldrabik.ui_model.IdTmdb
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CommentsViewModel @Inject constructor(
  private val repository: CommentsRepository,
  session: MdbListSession,
  dateFormatProvider: DateFormatProvider,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val state = MutableStateFlow(
    CommentsUiState(
      isSignedIn = session.isAuthorized(),
      dateFormat = dateFormatProvider.loadFullHourFormat(),
    ),
  )
  val uiState = state.asStateFlow()

  fun loadComments(
    type: String,
    id: IdTmdb,
  ) {
    if (!state.value.isSignedIn || state.value.isLoading || state.value.comments != null) return
    state.update { it.copy(isLoading = true) }
    viewModelScope.launch {
      try {
        val comments = repository.discussion(type, id).sortedByDescending { it.isMe }
        state.update { it.copy(comments = comments) }
      } catch (error: Throwable) {
        rethrowCancellation(error)
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      } finally {
        state.update { it.copy(isLoading = false) }
      }
    }
  }

  fun loadCommentReplies(comment: Comment) {
    if (comment.isLoading || comment.hasRepliesLoaded || comment.isReply()) return
    updateComment(comment, loading = true)
    viewModelScope.launch {
      try {
        val replies = repository.loadReplies(comment.id)
        updateComments { items ->
          val index = items.indexOfFirst { it.matches(comment) }
          if (index >= 0) {
            items[index] = comment.copy(hasRepliesLoaded = true, replies = replies.size.toLong())
            items.removeAll { it.parentId == comment.id }
            items.addAll(index + 1, replies)
          }
        }
      } catch (error: Throwable) {
        rethrowCancellation(error)
        updateComment(comment, loading = false)
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      }
    }
  }

  fun addNewComment(comment: Comment) {
    updateComments { items ->
      if (items.any { it.matches(comment) }) return@updateComments
      if (!comment.isReply()) {
        items.add(0, comment)
      } else {
        val index = items.indexOfFirst { !it.isReply() && it.id == comment.parentId }
        if (index < 0) return@updateComments
        val parent = items[index]
        items[index] =
          parent.copy(replies = parent.replies + 1, hasRepliesLoaded = parent.hasRepliesLoaded || parent.replies == 0L)
        val last = items.indexOfLast { it.parentId == parent.id }
        items.add(maxOf(index, last) + 1, comment)
      }
    }
  }

  fun deleteComment(comment: Comment) {
    if (!comment.isMe || comment.isLoading) return
    updateComment(comment, loading = true)
    viewModelScope.launch {
      try {
        repository.deleteComment(comment)
        updateComments { items ->
          items.removeAll { it.matches(comment) }
          if (comment.isReply()) {
            val index = items.indexOfFirst { !it.isReply() && it.id == comment.parentId }
            if (index >= 0) {
              val parent = items[index]
              items[index] = parent.copy(replies = (parent.replies - 1).coerceAtLeast(0))
            }
          }
        }
        messageChannel.send(MessageEvent.Info(R.string.textCommentDeleted))
      } catch (error: Throwable) {
        rethrowCancellation(error)
        updateComment(comment, loading = false)
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      }
    }
  }

  private fun updateComment(
    comment: Comment,
    loading: Boolean,
  ) {
    updateComments { items ->
      val index = items.indexOfFirst { it.matches(comment) }
      if (index >= 0) items[index] = items[index].copy(isLoading = loading)
    }
  }

  private fun updateComments(change: (MutableList<Comment>) -> Unit) {
    state.update {
      it.copy(
        comments = it.comments
          .orEmpty()
          .toMutableList()
          .also(change),
      )
    }
  }
}
