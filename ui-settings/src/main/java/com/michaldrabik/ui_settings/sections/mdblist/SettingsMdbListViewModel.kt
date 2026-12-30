package com.michaldrabik.ui_settings.sections.mdblist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListConnected
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.mdblist.MdbListAccount
import com.michaldrabik.ui_base.mdblist.MdbListSyncStatus
import com.michaldrabik.ui_base.mdblist.MdbListUploads
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_settings.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsMdbListViewModel @Inject constructor(
  private val settings: SettingsRepository,
  private val session: MdbListSession,
  private val account: MdbListAccount,
  private val syncStatus: MdbListSyncStatus,
  private val uploads: MdbListUploads,
  events: EventsManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private val state = MutableStateFlow(SettingsMdbListUiState())
  val uiState = state.asStateFlow()

  private var uploadJob: Job? = null

  init {
    viewModelScope.launch {
      events.events.collect { if (it == MdbListConnected || it == MdbListSyncAuthError) refreshSettings() }
    }
  }

  fun loadSettings() {
    viewModelScope.launch { refreshSettings() }
    uploadJob?.cancel()
    uploadJob = viewModelScope.launch {
      syncStatus.status.collectLatest { status ->
        val isReady = with(status) {
          isConnected && isOnline && sync == null && lastSync != null && limitedUntil == null && !hasPendingUploads
        }
        val review = if (isReady) uploads.review() else null
        state.update { it.copy(status = status, review = review) }
      }
    }
  }

  private suspend fun refreshSettings() {
    val settings = settings.load()
    state.update {
      it.copy(
        settings = settings,
        isSignedInMdbList = session.isAuthorized(),
        isSigningOut = false,
        mdbListUsername = session.username.orEmpty(),
      )
    }
  }

  fun logoutMdbList() {
    viewModelScope.launch {
      state.update { it.copy(isSigningOut = true) }
      try {
        account.disconnect()
        messageChannel.send(MessageEvent.Info(R.string.textMdbListLogoutSuccess))
      } catch (error: Throwable) {
        rethrowCancellation(error)
        messageChannel.send(MessageEvent.Error(R.string.errorMdbListRevoke))
      } finally {
        refreshSettings()
      }
    }
  }

  fun enableAutomaticImport(enable: Boolean) {
    viewModelScope.launch {
      account.setAutomaticImport(enable)
      refreshSettings()
    }
  }

  fun enableQuickRemove(enable: Boolean) {
    viewModelScope.launch {
      settings.update(settings.load().copy(mdbListQuickRemoveEnabled = enable))
      refreshSettings()
    }
  }

  fun enableQuickSync(enable: Boolean) {
    viewModelScope.launch {
      settings.update(settings.load().copy(mdbListQuickSyncEnabled = enable))
      refreshSettings()
    }
  }
}
