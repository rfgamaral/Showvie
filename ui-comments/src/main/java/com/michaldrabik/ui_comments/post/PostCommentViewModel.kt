package com.michaldrabik.ui_comments.post

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.errors.ErrorHelper
import com.michaldrabik.common.errors.ShowlyError.AccountLimitsError
import com.michaldrabik.common.errors.ShowlyError.CoroutineCancellation
import com.michaldrabik.common.errors.ShowlyError.UnauthorizedError
import com.michaldrabik.common.errors.ShowlyError.ValidationError
import com.michaldrabik.repository.CommentsRepository
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_comments.R
import com.michaldrabik.ui_model.Comment
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_navigation.java.NavigationArgs.ACTION_NEW_COMMENT
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PostCommentViewModel @Inject constructor(
  private val commentsRepository: CommentsRepository,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val loadingState = MutableStateFlow(false)
  private val successState = MutableStateFlow<Event<Pair<String, Comment>>?>(null)

  fun post(
    type: String,
    id: IdTmdb,
    text: String,
    spoiler: Boolean,
  ) = submit {
    commentsRepository.postComment(type, id, text, spoiler)
  }

  fun reply(
    parent: Comment,
    text: String,
    spoiler: Boolean,
  ) = submit {
    commentsRepository.postReply(parent, text, spoiler)
  }

  private fun submit(post: suspend () -> Comment) {
    if (loadingState.value) return
    loadingState.value = true
    viewModelScope.launch {
      try {
        successState.value = Event(Pair(ACTION_NEW_COMMENT, post()))
      } catch (error: Throwable) {
        handleError(error)
      }
    }
  }

  private suspend fun handleError(error: Throwable) {
    loadingState.value = false
    when (ErrorHelper.parse(error)) {
      is CoroutineCancellation -> {
        rethrowCancellation(error)
      }
      is ValidationError -> {
        messageChannel.send(MessageEvent.Error(R.string.errorCommentFormat))
      }
      AccountLimitsError -> messageChannel.send(MessageEvent.Error(R.string.errorMdbListRequestLimit))
      is UnauthorizedError -> {
        messageChannel.send(MessageEvent.Error(R.string.errorMdbListAuthorization))
      }
      else -> {
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      }
    }
  }

  val uiState = combine(
    loadingState,
    successState,
  ) { loadingState, successState ->
    PostCommentUiState(
      isLoading = loadingState,
      isSuccess = successState,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = PostCommentUiState(),
  )
}
