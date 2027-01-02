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
  private val mdbListCase: ProfileMdbListCase,
  private val syncStatus: MdbListSyncStatus,
  private val uploads: MdbListUploads,
  private val workManager: WorkManager,
  private val session: MdbListSession,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val state = MutableStateFlow(ProfileUiState(account = session.account.value))
  val uiState = state.asStateFlow()

  private var statusJob: Job? = null
  private var profileJob: Job? = null

  init {
    viewModelScope.launch {
      session.account.collect { account -> state.update { it.copy(account = account) } }
    }
  }

  fun load() {
    profileJob?.cancel()
    profileJob = viewModelScope.launch {
      session.account
        .map { it?.username }
        .distinctUntilChanged()
        .collectLatest { loadMdbList(it) }
    }
    statusJob?.cancel()
    statusJob = viewModelScope.launch {
      syncStatus.status.collect { status -> state.update { it.copy(status = status) } }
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

  private suspend fun loadMdbList(username: String?) {
    if (username == null) {
      state.update { it.copy(profile = null) }
      return
    }
    mdbListCase.loadProfile(username).collect { profile -> state.update { it.copy(profile = profile) } }
  }
}
