package com.michaldrabik.ui_base.common.sheets.ratings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.repository.RatingsRepository
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options.Operation
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.UserRating
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_OPTIONS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RatingsSheetViewModel @Inject constructor(
  private val savedStateHandle: SavedStateHandle,
  private val ratings: RatingsRepository,
  private val submission: RatingSubmission,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private companion object {
    const val INITIAL_RATING = 5F
  }

  private val state = MutableStateFlow(RatingsUiState())
  val uiState = state.asStateFlow()

  init {
    val options = requireNotNull(savedStateHandle.get<Options>(ARG_OPTIONS))
    viewModelScope.launch {
      try {
        val prompt = with(options) {
          draft?.prompt ?: RatingPrompt(
            id = id,
            type = RatingType.valueOf(type.name),
            title = "",
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            showId = showId,
          )
        }
        val rating = ratings.load(prompt.id, prompt.type.name.lowercase())
        val draft = savedStateHandle.get<RatingsListItem>("draft") ?: options.draft ?: RatingsListItem(prompt)
        val initial = if (rating == UserRating.EMPTY) INITIAL_RATING else rating.rating.coerceIn(1F..10F)
        val item = if (draft.rating > 0) draft else draft.copy(rating = initial)
        state.value = RatingsUiState(
          item = item,
          canRemove = rating != UserRating.EMPTY,
          canComment = item.hasComment || (prompt.type != RatingType.SEASON && submission.canComment()),
        )
      } catch (error: Throwable) {
        handleError(error)
      }
    }
  }

  fun edit(change: (RatingsListItem) -> RatingsListItem) {
    if (state.value.isLoading) return
    val item = change(state.value.item ?: return)
    savedStateHandle["draft"] = item
    state.value = state.value.copy(item = item)
  }

  fun saveRating(remove: Boolean = false) {
    val item = state.value.item ?: return
    if (state.value.isLoading || (!remove && item.rating == 0F)) return
    state.value = state.value.copy(isLoading = true)
    viewModelScope.launch {
      try {
        if (remove) {
          submission.remove(item.prompt)
        } else if (!submission.save(listOf(item))) {
          state.value = state.value.copy(isLoading = false, canRemove = true)
          messageChannel.send(MessageEvent.Error(R.string.errorRatingComment))
          return@launch
        }
        eventChannel.send(FinishUiEvent(operation = if (remove) Operation.REMOVE else Operation.SAVE))
      } catch (error: Throwable) {
        handleError(error)
      }
    }
  }

  private suspend fun handleError(error: Throwable) {
    rethrowCancellation(error)
    state.value = state.value.copy(isLoading = false)
    messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
  }
}
