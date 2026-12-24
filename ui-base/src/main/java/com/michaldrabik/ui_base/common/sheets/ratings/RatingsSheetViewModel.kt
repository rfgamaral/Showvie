package com.michaldrabik.ui_base.common.sheets.ratings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.michaldrabik.repository.RatingsRepository
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options.Operation
import com.michaldrabik.ui_base.common.sheets.ratings.RatingsBottomSheet.Options.Type
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.UserRating
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RatingsSheetViewModel @Inject constructor(
  private val ratings: RatingsRepository,
  private val workManager: WorkManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val loadingState = MutableStateFlow(false)
  private val ratingState = MutableStateFlow<UserRating?>(null)

  fun loadRating(
    idTmdb: IdTmdb,
    type: Type,
  ) {
    viewModelScope.launch {
      try {
        ratingState.value = ratings.load(idTmdb, type.name.lowercase())
      } catch (error: Throwable) {
        handleError(error)
      }
    }
  }

  fun saveRating(
    options: Options,
    rating: Float?,
  ) {
    viewModelScope.launch {
      if (loadingState.value) return@launch
      try {
        loadingState.value = true
        val queued = with(options) {
          ratings.setRating(id, type.name.lowercase(), rating, showId, seasonNumber, episodeNumber)
        }
        if (queued) QuickSyncWorker.schedule(workManager)
        eventChannel.send(FinishUiEvent(operation = if (rating == null) Operation.REMOVE else Operation.SAVE))
      } catch (error: Throwable) {
        loadingState.value = false
        handleError(error)
      }
    }
  }

  private suspend fun handleError(error: Throwable) {
    rethrowCancellation(error)
    messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
  }

  val uiState = combine(
    loadingState,
    ratingState,
  ) { s1, s2 ->
    RatingsUiState(
      isLoading = s1,
      rating = s2,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = RatingsUiState(),
  )
}
