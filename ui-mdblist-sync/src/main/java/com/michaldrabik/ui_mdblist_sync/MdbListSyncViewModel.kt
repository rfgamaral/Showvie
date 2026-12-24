package com.michaldrabik.ui_mdblist_sync

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.events.Event
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListConnected
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncProgress
import com.michaldrabik.ui_base.events.MdbListSyncStart
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.mdblist.MdbListSyncWorker
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Named

@HiltViewModel
class MdbListSyncViewModel @Inject constructor(
  @Named("networkPreferences") private val networkPreferences: SharedPreferences,
  private val userManager: MdbListSession,
  private val workManager: WorkManager,
  private val dateFormatProvider: DateFormatProvider,
  private val eventsManager: EventsManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val progressState = MutableStateFlow(false)
  private val progressStatusState = MutableStateFlow("")
  private val authorizedState = MutableStateFlow(false)
  private val dateFormatState = MutableStateFlow<DateTimeFormatter?>(null)
  private val mdbListSyncTimestampState = MutableStateFlow(0L)

  init {
    viewModelScope.launch {
      eventsManager.events.collect { handleEvent(it) }
    }
    viewModelScope.launch {
      workManager.getWorkInfosByTagFlow(MdbListSyncWorker.TAG_ID).collect { work ->
        progressState.value = work.any { it.state == WorkInfo.State.RUNNING }
      }
    }
  }

  fun invalidate() {
    viewModelScope.launch {
      authorizedState.value = userManager.isAuthorized()
      dateFormatState.value = dateFormatProvider.loadFullHourFormat()
      mdbListSyncTimestampState.value = networkPreferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0)
    }
  }

  fun handleEvent(event: Event) {
    viewModelScope.launch {
      when (event) {
        MdbListConnected -> invalidate()
        is MdbListSyncStart -> {
          progressState.value = true
          progressStatusState.value = ""
          messageChannel.send(MessageEvent.Info(R.string.textMdbListSyncStarted))
        }
        is MdbListSyncProgress -> {
          progressState.value = true
          progressStatusState.value = event.status
        }
        is MdbListSyncSuccess -> {
          progressState.value = false
          progressStatusState.value = ""
          mdbListSyncTimestampState.value = networkPreferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0)
          messageChannel.send(MessageEvent.Info(R.string.textMdbListSyncComplete))
        }
        is MdbListSyncError -> {
          progressState.value = false
          progressStatusState.value = ""
          val message = if (userManager.isRateLimited) {
            R.string.errorMdbListRequestLimit
          } else {
            R.string.textMdbListSyncError
          }
          messageChannel.send(MessageEvent.Error(message))
        }
        is MdbListSyncAuthError -> {
          progressState.value = false
          progressStatusState.value = ""
          messageChannel.send(MessageEvent.Error(R.string.errorMdbListAuthorization))
          eventChannel.send(MdbListSyncUiEvent.Finish)
        }
        else -> {
          Timber.d("Unsupported sync event")
        }
      }
    }
  }

  fun startSync() {
    MdbListSyncWorker.scheduleOneOff(workManager)
  }

  val uiState = combine(
    progressState,
    progressStatusState,
    authorizedState,
    dateFormatState,
    mdbListSyncTimestampState,
  ) { s1, s2, s3, s4, s5 ->
    MdbListSyncUiState(
      isProgress = s1,
      progressStatus = s2,
      isAuthorized = s3,
      dateFormat = s4,
      lastMdbListSyncTimestamp = s5,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = MdbListSyncUiState(),
  )
}
