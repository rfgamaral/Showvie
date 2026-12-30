package com.michaldrabik.ui_profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.mdblist.MdbListSyncStatus
import com.michaldrabik.ui_base.mdblist.MdbListSyncWorker
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_profile.cases.ProfileBackdropCase
import com.michaldrabik.ui_profile.cases.ProfileMdbListCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
  private val backdropCase: ProfileBackdropCase,
  private val mdbListCase: ProfileMdbListCase,
  private val syncStatus: MdbListSyncStatus,
  private val uploads: MdbListUploads,
  private val workManager: WorkManager,
  session: MdbListSession,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val state = MutableStateFlow(ProfileUiState(account = session.account.value))
  val uiState = state.asStateFlow()

  private var statusJob: Job? = null
  private var backdropJob: Job? = null

  init {
    viewModelScope.launch {
      session.account.collect { account -> state.update { it.copy(account = account) } }
    }
    viewModelScope.launch {
      session.account
        .map { it?.username }
        .distinctUntilChanged()
        .collectLatest { loadMdbList(it) }
    }
  }

  fun load() {
    loadBackdrop()
    statusJob?.cancel()
    statusJob = viewModelScope.launch {
      syncStatus.status.collect { status ->
        val isFinished = status.sync == null && state.value.status?.sync != null
        state.update { it.copy(status = status) }
        if (isFinished) loadBackdrop()
      }
    }
  }

  fun startSync() {
    MdbListSyncWorker.scheduleOneOff(workManager)
  }

  fun reviewUpload() {
    viewModelScope.launch {
      val review = uploads.review()
      if (review != null) eventChannel.send(ProfileUiEvent.ReviewUpload(review)) else startSync()
    }
  }

  private fun loadBackdrop() {
    backdropJob?.cancel()
    backdropJob = viewModelScope.launch {
      backdropCase.backdrop.collect { fanart -> state.update { it.copy(fanart = fanart) } }
    }
  }

  private suspend fun loadMdbList(username: String?) {
    state.update { it.copy(profile = null) }
    if (username == null) return
    val profile = mdbListCase.loadProfile(username)
    state.update { it.copy(profile = profile) }
  }
}
