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
import com.michaldrabik.ui_base.events.MdbListQuickSyncSuccess
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncProgress
import com.michaldrabik.ui_base.events.MdbListSyncStart
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.mdblist.MdbListSyncWorker
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Named

@HiltViewModel
class MdbListSyncViewModel @Inject constructor(
  @Named("networkPreferences") private val networkPreferences: SharedPreferences,
  private val userManager: MdbListSession,
  private val workManager: WorkManager,
  private val dateFormatProvider: DateFormatProvider,
  eventsManager: EventsManager,
  private val uploads: MdbListUploads,
  network: NetworkStatusProvider,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val state = MutableStateFlow(MdbListSyncUiState())
  val uiState = state.asStateFlow()

  init {
    viewModelScope.launch {
      network.status.collect { online -> state.update { it.copy(isOnline = online) } }
    }
    viewModelScope.launch {
      eventsManager.events.collect { handleEvent(it) }
    }
    viewModelScope.launch {
      workManager.getWorkInfosByTagFlow(MdbListSyncWorker.TAG_ID).collect { work ->
        state.update { it.copy(isProgress = work.any { task -> task.state == WorkInfo.State.RUNNING }) }
      }
    }
  }

  fun invalidate() {
    viewModelScope.launch {
      val authorized = userManager.isAuthorized()
      val format = dateFormatProvider.loadFullHourFormat()
      state.update { it.copy(isAuthorized = authorized, dateFormat = format) }
      if (authorized) refreshStatus()
    }
  }

  private suspend fun refreshStatus() {
    val last = networkPreferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0)
    val pending = uploads.hasPendingUploads()
    val review = if (pending) null else uploads.review()
    val error = when (networkPreferences.getString(MdbListSyncWorker.LAST_FAILED, null)) {
      "changed" -> R.string.textMdbListUploadChanged
      "failed" -> R.string.textMdbListSyncError
      else -> null
    }
    state.update { it.copy(lastMdbListSyncTimestamp = last, pending = pending, review = review, error = error) }
  }

  fun handleEvent(event: Event) {
    viewModelScope.launch {
      when (event) {
        MdbListConnected -> invalidate()
        is MdbListQuickSyncSuccess -> refreshStatus()
        is MdbListSyncStart -> {
          state.update { it.copy(isProgress = true, progressStatus = "") }
          messageChannel.send(MessageEvent.Info(R.string.textMdbListSyncStarted))
        }
        is MdbListSyncProgress -> {
          state.update { it.copy(isProgress = true, progressStatus = event.status) }
        }
        is MdbListSyncSuccess -> {
          state.update { it.copy(isProgress = false, progressStatus = "") }
          refreshStatus()
          messageChannel.send(MessageEvent.Info(R.string.textMdbListSyncComplete))
        }
        is MdbListSyncError -> {
          state.update { it.copy(isProgress = false, progressStatus = "") }
          refreshStatus()
          val message = if (userManager.isRateLimited) {
            R.string.errorMdbListRequestLimit
          } else {
            state.value.error ?: R.string.textMdbListSyncError
          }
          messageChannel.send(MessageEvent.Error(message))
        }
        is MdbListSyncAuthError -> {
          state.update { it.copy(isProgress = false, progressStatus = "") }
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
}
