package com.michaldrabik.showly2.ui.main

import android.annotation.SuppressLint
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.Mode
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.showly2.ui.main.cases.MainAnnouncementsCase
import com.michaldrabik.showly2.ui.main.cases.MainBackupCase
import com.michaldrabik.showly2.ui.main.cases.MainClearingCase
import com.michaldrabik.showly2.ui.main.cases.MainInitialsCase
import com.michaldrabik.showly2.ui.main.cases.MainMdbListCase
import com.michaldrabik.showly2.ui.main.cases.MainModesCase
import com.michaldrabik.showly2.ui.main.cases.MainTipsCase
import com.michaldrabik.showly2.ui.main.cases.deeplink.MainDeepLinksCase
import com.michaldrabik.showly2.utilities.deeplink.DeepLinkBundle
import com.michaldrabik.showly2.utilities.deeplink.DeepLinkSource
import com.michaldrabik.ui_base.mdblist.MdbListAccount
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.combine
import com.michaldrabik.ui_base.utilities.extensions.launchDelayed
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.Tip
import com.michaldrabik.ui_settings.helpers.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@SuppressLint("StaticFieldLeak")
@HiltViewModel
class MainViewModel @Inject constructor(
  private val initCase: MainInitialsCase,
  private val tipsCase: MainTipsCase,
  private val account: MdbListAccount,
  private val mdbListCase: MainMdbListCase,
  private val backupCase: MainBackupCase,
  private val clearingCase: MainClearingCase,
  private val announcementsCase: MainAnnouncementsCase,
  private val modesCase: MainModesCase,
  private val linksCase: MainDeepLinksCase,
  private val settingsRepository: SettingsRepository,
  private val ratingPrompts: RatingPromptsRepository,
) : ViewModel() {

  private val loadingState = MutableStateFlow(false)
  private val maskState = MutableStateFlow(false)
  private val initialRunEvent = MutableStateFlow<Event<Boolean>?>(null)
  private val initialLanguageEvent = MutableStateFlow<Event<AppLanguage>?>(null)
  private val whatsNewEvent = MutableStateFlow<Event<Boolean>?>(null)
  private val connection = MutableStateFlow<Event<Boolean>?>(null)
  private val openLinkEvent = MutableStateFlow<Event<DeepLinkBundle>?>(null)

  private val ratingRemindersState = MutableStateFlow(emptyList<RatingPrompt>())
  val ratingReminders = ratingRemindersState.asStateFlow()

  private var loadRemindersJob: Job? = null
  private var dismissRemindersJob: Job? = null

  fun initialize() {
    viewModelScope.launch {
      val isInitialRun = checkInitialRun()
      with(initCase) {
        saveInstallTimestamp()
      }
      checkApi13Locale(isInitialRun)
    }
  }

  private suspend fun checkInitialRun(): Boolean {
    val isInitialRun = initCase.isInitialRun()
    if (isInitialRun) {
      initCase.setInitialRun(false)
      initCase.setInitialNotifications()
      initCase.setInitialCountry()
    }

    val showWhatsNew = initCase.showWhatsNew(isInitialRun)

    initialRunEvent.value = Event(isInitialRun)
    whatsNewEvent.value = Event(showWhatsNew)

    return isInitialRun
  }

  fun setLanguage(appLanguage: AppLanguage) = initCase.setLanguage(appLanguage)

  fun checkInitialLanguage() {
    viewModelScope.launch {
      val initialLanguage = initCase.checkInitialLanguage()
      initialLanguageEvent.value = Event(initialLanguage)
      maskState.value = true
    }
  }

  private fun checkApi13Locale(isInitialRun: Boolean) {
    if (!isInitialRun && !settingsRepository.isLocaleInitialised) {
      settingsRepository.isLocaleInitialised = true
      val locale = LocaleListCompat.forLanguageTags(settingsRepository.language)
      AppCompatDelegate.setApplicationLocales(locale)
    }
  }

  fun refreshAnnouncements() {
    viewModelScope.launch {
      announcementsCase.refreshAnnouncements()
    }
  }

  fun checkMdbListOnOpen() {
    viewModelScope.launch { account.checkOnOpen() }
  }

  fun refreshMdbListSyncSchedule() {
    viewModelScope.launch {
      mdbListCase.run {
        refreshMdbListSyncSchedule()
        refreshMdbListQuickSync()
      }
    }
  }

  fun loadRatingReminders() {
    loadRemindersJob?.cancel()
    loadRemindersJob = viewModelScope.launch {
      dismissRemindersJob?.join()
      ratingRemindersState.value = ratingPrompts.loadReminders()
    }
  }

  fun dismissRatingReminders() {
    loadRemindersJob?.cancel()
    val prompts = ratingRemindersState.value
    ratingRemindersState.value = emptyList()
    dismissRemindersJob = viewModelScope.launch { ratingPrompts.dismiss(prompts) }
  }

  fun refreshBackupExportSchedule() {
    backupCase.run {
      refreshBackupExportSchedule()
    }
  }

  fun setMode(mode: Mode) = modesCase.setMode(mode)

  fun getMode(): Mode = modesCase.getMode()

  fun isTipShown(tip: Tip) = tipsCase.isTipShown(tip)

  fun setTipShown(tip: Tip) = tipsCase.setTipShown(tip)

  fun hasMoviesEnabled(): Boolean = settingsRepository.isMoviesEnabled

  fun clearMask() {
    maskState.value = false
  }

  fun connectMdbList(url: String) {
    viewModelScope.launch {
      try {
        loadingState.value = true
        maskState.value = true
        account.connect(url)
        connection.value = Event(true)
      } catch (error: Throwable) {
        rethrowCancellation(error)
        connection.value = Event(false)
      } finally {
        loadingState.value = false
        maskState.value = false
      }
    }
  }

  fun openDeepLink(source: DeepLinkSource) {
    viewModelScope.launch {
      val progressJob = launchDelayed(750) {
        loadingState.value = true
        maskState.value = true
      }
      try {
        val result = linksCase.resolve(source)
        openLinkEvent.value = Event(result)
      } catch (error: Throwable) {
        rethrowCancellation(error)
        openLinkEvent.value = Event(DeepLinkBundle.EMPTY)
      } finally {
        progressJob.cancelAndJoin()
        loadingState.value = false
        maskState.value = false
      }
    }
  }

  override fun onCleared() {
    clearingCase.clear()
    super.onCleared()
  }

  val uiState = combine(
    initialRunEvent,
    initialLanguageEvent,
    whatsNewEvent,
    openLinkEvent,
    loadingState,
    maskState,
    connection,
  ) { s1, s2, s3, s4, s5, s6, s7 ->
    MainUiState(
      isInitialRun = s1,
      initialLanguage = s2,
      showWhatsNew = s3,
      openLink = s4,
      isLoading = s5,
      showMask = s6,
      connection = s7,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = MainUiState(),
  )
}
