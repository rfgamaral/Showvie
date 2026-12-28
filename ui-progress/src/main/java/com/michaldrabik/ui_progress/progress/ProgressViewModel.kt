package com.michaldrabik.ui_progress.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.common.shows.ShowMembershipCase
import com.michaldrabik.ui_base.mdblist.MdbListSyncWorker
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.EpisodeBundle
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_progress.R
import com.michaldrabik.ui_progress.helpers.ProgressTranslations
import com.michaldrabik.ui_progress.main.EpisodeCheckActionUiEvent
import com.michaldrabik.ui_progress.main.ProgressMainUiState
import com.michaldrabik.ui_progress.main.RequestWidgetsUpdate
import com.michaldrabik.ui_progress.progress.cases.ProgressFiltersCase
import com.michaldrabik.ui_progress.progress.cases.ProgressHeadersCase
import com.michaldrabik.ui_progress.progress.cases.ProgressItemsCase
import com.michaldrabik.ui_progress.progress.cases.ProgressSortOrderCase
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ProgressViewModel @Inject constructor(
  private val itemsCase: ProgressItemsCase,
  private val headersCase: ProgressHeadersCase,
  private val sortOrderCase: ProgressSortOrderCase,
  private val filtersCase: ProgressFiltersCase,
  private val membership: ShowMembershipCase,
  private val catalog: SyncCatalog,
  private val network: NetworkStatusProvider,
  private val imagesProvider: ShowImagesProvider,
  private val session: MdbListSession,
  private val workManager: WorkManager,
  private val translations: ProgressTranslations,
  private val settingsRepository: SettingsRepository,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private var loadItemsJob: Job? = null

  private val itemsState = MutableStateFlow<List<ProgressListItem>?>(null)
  private val loadingState = MutableStateFlow(false)
  private val overscrollState = MutableStateFlow(false)
  private val scrollState = MutableStateFlow(Event(false))
  private val sortOrderState = MutableStateFlow<Event<Triple<SortOrder, SortType, Boolean>>?>(null)

  private var searchQuery: String? = null
  private var timestamp = 0L

  fun onParentState(state: ProgressMainUiState) {
    when {
      this.timestamp != state.timestamp && state.timestamp != 0L -> {
        this.timestamp = state.timestamp ?: 0L
        loadItems(resetScroll = state.resetScroll?.consume() == true)
      }
      this.searchQuery != state.searchQuery -> {
        this.searchQuery = state.searchQuery
        loadItems(resetScroll = state.searchQuery.isNullOrBlank())
      }
    }
  }

  private fun loadItems(resetScroll: Boolean = false) {
    loadItemsJob?.cancel()
    loadItemsJob = viewModelScope.launch {
      loadingState.value = true

      val items = itemsCase.loadItems(searchQuery ?: "")
      itemsState.value = items
      loadingState.value = false
      scrollState.value = Event(resetScroll)
      overscrollState.value = session.isAuthorized() && items.isNotEmpty()

      eventChannel.send(RequestWidgetsUpdate)
      if (filtersCase.active == ProgressListItem.Filters.Filter.DROPPED && network.isOnline()) {
        loadMissingEpisodes(items)
      }
    }
  }

  private suspend fun loadMissingEpisodes(items: List<ProgressListItem>) {
    var changed = false
    for (item in items.filterIsInstance<ProgressListItem.Episode>()) {
      if (item.episode != null || item.show.airedEpisodes in 1..item.watchedCount) continue
      try {
        if (catalog.ensureEpisodes(item.show.tmdbId, skipUnavailable = true)) changed = true
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        Timber.w(error)
      }
    }
    if (changed) itemsState.value = itemsCase.loadItems(searchQuery ?: "")
  }

  fun loadSortOrder() {
    if (itemsState.value?.isEmpty() == true) return
    viewModelScope.launch {
      val sortOrder = sortOrderCase.loadSortOrder()
      sortOrderState.value = Event(sortOrder)
    }
  }

  fun onEpisodeChecked(episode: ProgressListItem.Episode) {
    viewModelScope.launch {
      val bundle = EpisodeBundle(episode.requireEpisode(), episode.requireSeason(), episode.show)
      eventChannel.send(
        EpisodeCheckActionUiEvent(
          episode = bundle,
          dateSelectionType = settingsRepository.progressDateSelectionType,
        ),
      )
    }
  }

  fun findMissingImage(
    item: ProgressListItem,
    force: Boolean,
  ) {
    check(item is ProgressListItem.Episode)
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

  fun findMissingTranslation(item: ProgressListItem) {
    check(item is ProgressListItem.Episode)
    viewModelScope.launch {
      val result = translations.load(item.show, item.episode, item.translations) ?: return@launch
      updateItem(item) { it.copy(translations = result) }
    }
  }

  fun setSortOrder(
    sortOrder: SortOrder,
    sortType: SortType,
    newAtTop: Boolean,
  ) {
    sortOrderCase.setSortOrder(sortOrder, sortType, newAtTop)
    loadItems(resetScroll = true)
  }

  fun setFilter(filter: ProgressListItem.Filters.Filter?) {
    filtersCase.active = filter
    loadItems(resetScroll = true)
  }

  fun resumeShow(show: Show) {
    viewModelScope.launch {
      try {
        membership.resumeDropped(show)
        loadItems()
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        Timber.e(error)
        messageChannel.send(MessageEvent.Error(R.string.errorGeneral))
      }
    }
  }

  fun toggleHeaderCollapsed(headerType: ProgressListItem.Header.Type) {
    headersCase.toggleHeaderCollapsed(headerType)
    loadItems()
  }

  fun startMdbListSync() {
    MdbListSyncWorker.scheduleOneOff(workManager)
  }

  private fun updateItem(
    item: ProgressListItem.Episode,
    update: (ProgressListItem.Episode) -> ProgressListItem.Episode,
  ) {
    itemsState.update { items ->
      items?.map {
        if (it is ProgressListItem.Episode && it.isSameAs(item) && it.episode == item.episode) update(it) else it
      }
    }
    scrollState.update { Event(false) }
  }

  val uiState = combine(
    itemsState,
    scrollState,
    sortOrderState,
    loadingState,
    overscrollState,
  ) { s1, s2, s3, s4, s5 ->
    ProgressUiState(
      items = s1,
      scrollReset = s2,
      sortOrder = s3,
      isLoading = s4,
      isOverScrollEnabled = s5,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = ProgressUiState(),
  )
}
