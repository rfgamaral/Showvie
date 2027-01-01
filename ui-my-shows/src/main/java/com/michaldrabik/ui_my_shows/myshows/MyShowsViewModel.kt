package com.michaldrabik.ui_my_shows.myshows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.Config
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.common.CollectionLayout
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListSyncAuthError
import com.michaldrabik.ui_base.events.MdbListSyncError
import com.michaldrabik.ui_base.events.MdbListSyncSuccess
import com.michaldrabik.ui_base.events.ReloadData
import com.michaldrabik.ui_base.utilities.events.Event
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.ImageType.POSTER
import com.michaldrabik.ui_model.MyShowsSection.ALL
import com.michaldrabik.ui_model.MyShowsSection.RECENTS
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_model.UserRating
import com.michaldrabik.ui_my_shows.main.FollowedShowsUiState
import com.michaldrabik.ui_my_shows.myshows.cases.MyShowsLoadShowsCase
import com.michaldrabik.ui_my_shows.myshows.cases.MyShowsRatingsCase
import com.michaldrabik.ui_my_shows.myshows.cases.MyShowsSortingCase
import com.michaldrabik.ui_my_shows.myshows.cases.MyShowsTranslationsCase
import com.michaldrabik.ui_my_shows.myshows.recycler.MyShowsItem
import com.michaldrabik.ui_my_shows.myshows.recycler.MyShowsItem.Type
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import com.michaldrabik.ui_base.events.Event as EventSync

@HiltViewModel
class MyShowsViewModel @Inject constructor(
  private val loadShowsCase: MyShowsLoadShowsCase,
  private val sortingCase: MyShowsSortingCase,
  private val ratingsCase: MyShowsRatingsCase,
  private val translationsCase: MyShowsTranslationsCase,
  private val settingsRepository: SettingsRepository,
  private val imagesProvider: ShowImagesProvider,
  private val eventsManager: EventsManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private var loadItemsJob: Job? = null

  private val itemsState = MutableStateFlow<List<MyShowsItem>?>(null)
  private val loadingTranslations = mutableSetOf<Long>()
  private val itemsUpdateState = MutableStateFlow<Event<List<Type>?>?>(null)
  val layout = CollectionLayout(settingsRepository.viewMode::myShowsViewMode)
  private val showEmptyViewState = MutableStateFlow(false)

  private var searchQuery: String? = null

  init {
    viewModelScope.launch { eventsManager.events.collect { onEvent(it) } }
  }

  fun onParentState(state: FollowedShowsUiState) {
    when {
      this.searchQuery != state.searchQuery -> {
        this.searchQuery = state.searchQuery
        val resetScrolls =
          if (state.searchQuery.isNullOrBlank()) {
            listOf(Type.ALL_SHOWS_ITEM)
          } else {
            emptyList()
          }
        loadShows(resetScroll = resetScrolls)
      }
    }
  }

  fun loadShows(resetScroll: List<Type>? = null) {
    loadItemsJob?.cancel()
    loadItemsJob = viewModelScope.launch {
      val settings = settingsRepository.load()
      val ratings = ratingsCase.loadRatings()
      val sortOrder = settingsRepository.sorting.myShowsAllSortOrder
      val networks = settingsRepository.filters.myShowsNetworks
      val genres = settingsRepository.filters.myShowsGenres

      val history = loadShowsCase.loadAllShows()
      val trackedIds = loadShowsCase.loadTrackedIds()
      val spoilers = loadShowsCase.loadSpoilers(history, trackedIds)
      val shows = history
        .map {
          toListItemAsync(
            itemType = Type.ALL_SHOWS_ITEM,
            show = it,
            type = POSTER,
            userRating = ratings[it.ids.tmdb],
            sortOrder = sortOrder,
            spoilers = spoilers.getValue(it.tmdbId),
          )
        }.awaitAll()

      val seasons = loadShowsCase.loadSeasonsForShows(shows.map { it.show.tmdbId })
      val allShows = loadShowsCase.filterSectionShows(
        allShows = shows,
        allSeasons = seasons,
        trackedIds = trackedIds,
        searchQuery = searchQuery,
        networks = networks.flatMap { network -> network.channels.map { it } },
        genres = genres.map { it.slug },
      )

      val recentShows = if (settings.myRecentsAmount > 0) {
        history
          .sortedWith(compareByDescending<Show> { it.createdAt }.thenByDescending { it.tmdbId })
          .take(settings.myRecentsAmount)
          .map {
            toListItemAsync(
              itemType = Type.RECENT_SHOWS,
              show = it,
              type = ImageType.FANART,
              userRating = ratings[it.ids.tmdb],
              sortOrder = null,
              spoilers = spoilers.getValue(it.tmdbId),
            )
          }.awaitAll()
      } else {
        emptyList()
      }

      val isNotSearching = searchQuery.isNullOrBlank()
      val listItems = mutableListOf<MyShowsItem>()
      listItems.run {
        if (isNotSearching && recentShows.isNotEmpty()) {
          add(MyShowsItem.createHeader(RECENTS, recentShows.count(), null, null, null))
          add(MyShowsItem.createRecentsSection(recentShows))
        }
        if (shows.isNotEmpty()) {
          add(
            MyShowsItem.createHeader(
              section = settingsRepository.filters.myShowsType,
              itemCount = allShows.count(),
              sortOrder = sortingCase.loadSectionSortOrder(ALL),
              networks = settingsRepository.filters.myShowsNetworks,
              genres = settingsRepository.filters.myShowsGenres,
            ),
          )
          addAll(allShows)
        }
      }

      itemsState.value = listItems
      if (isNotSearching) recentShows.forEach(::loadMissingTranslation)
      itemsUpdateState.value = Event(resetScroll)
      showEmptyViewState.value = shows.isEmpty()
    }
  }

  fun setSortOrder(
    sortOrder: SortOrder,
    sortType: SortType,
  ) {
    viewModelScope.launch {
      sortingCase.setSectionSortOrder(ALL, sortOrder, sortType)
      loadShows()
    }
  }

  fun loadMissingImage(
    item: MyShowsItem,
    force: Boolean,
  ) {
    viewModelScope.launch {
      updateImage(item, isLoading = true)
      try {
        val image = imagesProvider.loadRemoteImage(item.show, item.image.type, force)
        updateImage(item, isLoading = false, image = image)
      } catch (t: Throwable) {
        updateImage(item, isLoading = false, image = Image.createUnavailable(item.image.type))
      }
    }
  }

  fun loadMissingTranslation(item: MyShowsItem) {
    if (item.translation != null || translationsCase.getLanguage() == Config.DEFAULT_LANGUAGE) return
    if (!loadingTranslations.add(item.show.tmdbId)) return
    viewModelScope.launch {
      try {
        val translation = translationsCase.loadTranslation(item.show, false)

        fun translate(row: MyShowsItem) = if (row isSameAs item) row.copy(translation = translation) else row

        itemsState.value = itemsState.value?.map { row ->
          row.recentsSection?.let { MyShowsItem.createRecentsSection(it.items.map(::translate)) } ?: translate(row)
        }
      } catch (error: Throwable) {
        Timber.e(error)
      } finally {
        loadingTranslations.remove(item.show.tmdbId)
      }
    }
  }

  private fun updateImage(
    item: MyShowsItem,
    isLoading: Boolean,
    image: Image = item.image,
  ) {
    itemsState.value = itemsState.value?.map {
      if (it isSameAs item) it.copy(isLoading = isLoading, image = image) else it
    }
  }

  private fun CoroutineScope.toListItemAsync(
    itemType: Type,
    show: Show,
    type: ImageType = POSTER,
    userRating: UserRating?,
    sortOrder: SortOrder?,
    spoilers: MyShowsItem.Spoilers,
  ) = async {
    val image = imagesProvider.findCachedImage(show, type)
    val translation = translationsCase.loadTranslation(show, true)
    MyShowsItem(
      type = itemType,
      header = null,
      recentsSection = null,
      show = show,
      image = image,
      isLoading = false,
      translation = translation,
      userRating = userRating?.rating,
      sortOrder = sortOrder,
      spoilers = spoilers,
    )
  }

  private fun onEvent(event: EventSync) =
    when (event) {
      is MdbListSyncSuccess -> loadShows()
      is MdbListSyncError -> loadShows()
      is MdbListSyncAuthError -> loadShows()
      is ReloadData -> loadShows()
      else -> Unit
    }

  val uiState = combine(
    itemsState,
    itemsUpdateState,
    layout.mode,
    showEmptyViewState,
  ) { s1, s2, s3, s4 ->
    MyShowsUiState(
      items = s1,
      resetScrollMap = s2,
      viewMode = s3,
      showEmptyView = s4,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = MyShowsUiState(),
  )
}
