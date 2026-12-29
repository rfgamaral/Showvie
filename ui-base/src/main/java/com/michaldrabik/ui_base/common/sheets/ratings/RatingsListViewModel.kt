package com.michaldrabik.ui_base.common.sheets.ratings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_OPTIONS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RatingsListViewModel @Inject constructor(
  private val savedStateHandle: SavedStateHandle,
  private val submission: RatingSubmission,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val state = MutableStateFlow(
    RatingsListUiState(items = savedStateHandle.get<ArrayList<RatingsListItem>>(ARG_OPTIONS).orEmpty()),
  )
  val uiState = state.asStateFlow()

  init {
    viewModelScope.launch {
      val enabled = submission.canComment()
      state.value = state.value.copy(canComment = enabled)
    }
  }

  fun edit(
    prompt: RatingPrompt,
    change: (RatingsListItem) -> RatingsListItem,
  ) {
    if (!state.value.isLoading) update(prompt, change)
  }

  private fun update(
    prompt: RatingPrompt,
    change: (RatingsListItem) -> RatingsListItem,
  ) {
    val items = ArrayList(state.value.items)
    val index = items.indexOfFirst { it.prompt == prompt }
    if (index < 0) return
    items[index] = change(items[index])
    savedStateHandle[ARG_OPTIONS] = items
    state.value = state.value.copy(items = items)
  }

  fun saveRatings() {
    val current = state.value
    if (current.isLoading || current.requiresRating || current.count == 0) return
    state.value = current.copy(isLoading = true)
    viewModelScope.launch {
      try {
        val rated = current.items.filter { it.rating > 0 }
        val success = submission.save(rated) { prompt ->
          update(prompt) { it.copy(comment = "", spoiler = false, expanded = false) }
        }
        if (success) {
          eventChannel.send(RatingsSavedUiEvent(rated.size))
        } else {
          state.value = state.value.copy(isLoading = false)
          messageChannel.send(MessageEvent.Error(R.string.errorRatingComment))
        }
      } catch (error: Throwable) {
        rethrowCancellation(error)
        state.value = state.value.copy(isLoading = false)
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      }
    }
  }
}
