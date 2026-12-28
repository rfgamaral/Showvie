package com.michaldrabik.ui_progress.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_model.HistoryPeriod
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_progress.helpers.ProgressTranslations
import com.michaldrabik.ui_progress.history.entities.HistoryListItem
import com.michaldrabik.ui_progress.history.usecases.GetHistoryItemsCase
import com.michaldrabik.ui_progress.main.ProgressMainUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class HistoryViewModel @Inject constructor(
  private val getHistoryItemsCase: GetHistoryItemsCase,
  private val settingsRepository: SettingsRepository,
  private val translations: ProgressTranslations,
  private val imagesProvider: ShowImagesProvider,
) : ViewModel() {

  private val initialState = HistoryUiState()

  private val itemsState = MutableStateFlow(initialState.items)
  private val loadingState = MutableStateFlow(initialState.isLoading)
  private val resetScrollEvent = MutableStateFlow(initialState.resetScrollEvent)

  private var itemsJob: Job? = null

  private var searchQuery: String? = null
  private var timestamp = 0L

  fun handleParentAction(state: ProgressMainUiState) {
    when {
      timestamp != state.timestamp && state.timestamp != 0L -> {
        timestamp = state.timestamp ?: 0L
        loadItems()
      }
      this.searchQuery != state.searchQuery -> {
        this.searchQuery = state.searchQuery
        loadItems()
      }
    }
  }

  private fun loadItems(resetScroll: Boolean = false) {
    itemsJob?.cancel()
    itemsJob = viewModelScope.launch {
      val loadingJob = launch {
        delay(1000)
        loadingState.update { true }
      }
      try {
        val items = getHistoryItemsCase.loadItems(searchQuery)
        itemsState.update { items }
        resetScrollEvent.update { Event(resetScroll) }
        loadingState.update { false }
      } finally {
        loadingJob.cancel()
      }
    }
  }

  fun setPeriod(period: HistoryPeriod) {
    settingsRepository.filters.historyShowsPeriod = period
    loadItems(resetScroll = true)
  }

  fun findMissingImage(
    item: HistoryListItem,
    force: Boolean,
  ) {
    check(item is HistoryListItem.Episode)
    viewModelScope.launch {
      updateItem(item) { it.copy(isLoading = true) }
      try {
        val image = imagesProvider.loadRemoteImage(item.show, item.image.type, force)
        updateItem(item) { it.copy(image = image, isLoading = false) }
      } catch (t: Throwable) {
        val unavailable = Image.createUnavailable(item.image.type)
        updateItem(item) { it.copy(image = unavailable, isLoading = false) }
      }
    }
  }

  fun findMissingTranslation(item: HistoryListItem) {
    check(item is HistoryListItem.Episode)
    viewModelScope.launch {
      val result = translations.load(item.show, item.episode, item.translations) ?: return@launch
      updateItem(item) { it.copy(translations = result) }
    }
  }

  private fun updateItem(
    item: HistoryListItem.Episode,
    update: (HistoryListItem.Episode) -> HistoryListItem.Episode,
  ) {
    itemsState.update { items ->
      items.map {
        if (it is HistoryListItem.Episode && it.isSameAs(item)) update(it) else it
      }
    }
  }

  val uiState = combine(
    itemsState,
    loadingState,
    resetScrollEvent,
  ) { s1, s2, s3 ->
    HistoryUiState(
      items = s1,
      isLoading = s2,
      resetScrollEvent = s3,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = HistoryUiState(),
  )
}
