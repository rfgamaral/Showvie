package com.michaldrabik.ui_base.common.sheets.ratings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.michaldrabik.repository.RatingsRepository
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_OPTIONS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RatingsListViewModel @Inject constructor(
  private val savedStateHandle: SavedStateHandle,
  private val ratings: RatingsRepository,
  private val workManager: WorkManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  companion object {
    private const val ARG_RATINGS = "ARG_RATINGS"
  }

  private val prompts = savedStateHandle.get<ArrayList<RatingPrompt>>(ARG_OPTIONS).orEmpty()
  private val loadingState = MutableStateFlow(false)
  private val ratingsState = savedStateHandle.getStateFlow(ARG_RATINGS, FloatArray(prompts.size))

  fun setRating(
    prompt: RatingPrompt,
    rating: Float,
  ) {
    if (loadingState.value) return
    savedStateHandle[ARG_RATINGS] = ratingsState.value.copyOf().also { it[prompts.indexOf(prompt)] = rating }
  }

  fun saveRatings() {
    viewModelScope.launch {
      if (loadingState.value) return@launch
      try {
        loadingState.value = true
        val rated = createItems(ratingsState.value).filter { it.rating > 0 }
        if (ratings.setRatings(rated.associate { it.prompt to it.rating })) QuickSyncWorker.schedule(workManager)
        eventChannel.send(RatingsSavedUiEvent(rated.size))
      } catch (error: Throwable) {
        loadingState.value = false
        rethrowCancellation(error)
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      }
    }
  }

  private fun createItems(ratings: FloatArray) =
    prompts.mapIndexed { index, prompt -> RatingsListItem(prompt, ratings[index]) }

  val uiState = combine(
    loadingState,
    ratingsState,
  ) { s1, s2 ->
    RatingsListUiState(
      isLoading = s1,
      items = createItems(s2),
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = RatingsListUiState(items = createItems(ratingsState.value)),
  )
}
