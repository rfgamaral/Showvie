package com.michaldrabik.ui_my_movies.mymovies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.Config.DEFAULT_LANGUAGE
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
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.MyMoviesSection.ALL
import com.michaldrabik.ui_model.MyMoviesSection.RECENTS
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_model.UserRating
import com.michaldrabik.ui_my_movies.main.FollowedMoviesUiState
import com.michaldrabik.ui_my_movies.mymovies.cases.MyMoviesLoadCase
import com.michaldrabik.ui_my_movies.mymovies.cases.MyMoviesRatingsCase
import com.michaldrabik.ui_my_movies.mymovies.cases.MyMoviesSortingCase
import com.michaldrabik.ui_my_movies.mymovies.recycler.MyMoviesItem
import com.michaldrabik.ui_my_movies.mymovies.recycler.MyMoviesItem.Type
import com.michaldrabik.ui_my_movies.mymovies.recycler.MyMoviesItem.Type.ALL_MOVIES_ITEM
import com.michaldrabik.ui_my_movies.mymovies.recycler.MyMoviesItem.Type.RECENT_MOVIES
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
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import com.michaldrabik.ui_base.events.Event as EventSync

@HiltViewModel
class MyMoviesViewModel @Inject constructor(
  private val loadMoviesCase: MyMoviesLoadCase,
  private val ratingsCase: MyMoviesRatingsCase,
  private val sortingCase: MyMoviesSortingCase,
  private val settingsRepository: SettingsRepository,
  private val eventsManager: EventsManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private var loadItemsJob: Job? = null

  private val itemsState = MutableStateFlow<List<MyMoviesItem>?>(null)
  private val loadingTranslations = mutableSetOf<Long>()
  private val itemsUpdateState = MutableStateFlow<Event<Boolean>?>(null)
  val layout = CollectionLayout(settingsRepository.viewMode::myMoviesViewMode)
  private val showEmptyViewState = MutableStateFlow(false)

  private var searchQuery: String? = null

  init {
    viewModelScope.launch { eventsManager.events.collect { onEvent(it) } }
  }

  fun onParentState(state: FollowedMoviesUiState) {
    when {
      this.searchQuery != state.searchQuery -> {
        this.searchQuery = state.searchQuery
        loadMovies(notifyListsUpdate = state.searchQuery.isNullOrBlank())
      }
    }
  }

  fun loadMovies(notifyListsUpdate: Boolean = false) {
    loadItemsJob?.cancel()
    loadItemsJob = viewModelScope.launch {
      val settings = loadMoviesCase.loadSettings()
      val dateFormat = loadMoviesCase.loadDateFormat()
      val watchFormat = loadMoviesCase.loadWatchFormat()
      val ratings = ratingsCase.loadRatings()
      val sortOrder = sortingCase.loadSortOrder()
      val genresFilter = settingsRepository.filters.myMoviesGenres
      val spoilers = settingsRepository.spoilers.getAll()

      val movies = loadMoviesCase
        .loadAll()
        .map {
          toListItemAsync(
            itemType = ALL_MOVIES_ITEM,
            movie = it,
            watchFormat = watchFormat,
            dateFormat = dateFormat,
            type = POSTER,
            userRating = ratings[it.ids.tmdb],
            sortOrder = sortOrder.first,
            spoilers = spoilers,
          )
        }.awaitAll()

      val allMovies = loadMoviesCase.filterSectionMovies(
        allMovies = movies,
        sortOrder = sortOrder,
        genres = genresFilter.map { it.slug },
        searchQuery = searchQuery,
      )
      val recentMovies = if (settings.myRecentsAmount > 0) {
        loadMoviesCase
          .loadRecentMovies()
          .map {
            toListItemAsync(
              itemType = RECENT_MOVIES,
              movie = it,
              dateFormat = dateFormat,
              type = ImageType.FANART,
              userRating = ratings[it.ids.tmdb],
              sortOrder = sortOrder.first,
              spoilers = spoilers,
            )
          }.awaitAll()
      } else {
        emptyList()
      }

      val isNotSearching = searchQuery.isNullOrBlank()
      val hasAnyFilters = genresFilter.isNotEmpty()
      val listItems = mutableListOf<MyMoviesItem>()
      listItems.run {
        if (isNotSearching && recentMovies.isNotEmpty()) {
          add(MyMoviesItem.createHeader(RECENTS, recentMovies.count(), null, null))
          add(MyMoviesItem.createRecentsSection(recentMovies))
        }
        if (allMovies.isNotEmpty() || hasAnyFilters) {
          add(
            MyMoviesItem.createHeader(
              section = ALL,
              itemCount = allMovies.count(),
              sortOrder = sortOrder,
              genres = genresFilter,
            ),
          )
          addAll(allMovies)
        }
      }

      itemsState.value = listItems
      if (isNotSearching) recentMovies.forEach(::loadMissingTranslation)
      itemsUpdateState.value = Event(notifyListsUpdate)
      showEmptyViewState.value = movies.isEmpty()
    }
  }

  fun setSortOrder(
    order: SortOrder,
    type: SortType,
  ) {
    viewModelScope.launch {
      sortingCase.setSortOrder(order, type)
      loadMovies(notifyListsUpdate = true)
    }
  }

  fun loadMissingImage(
    item: MyMoviesItem,
    force: Boolean,
  ) {
    viewModelScope.launch {
      updateImage(item, isLoading = true)
      try {
        val image = loadMoviesCase.loadMissingImage(item.movie, item.image.type, force)
        updateImage(item, isLoading = false, image = image)
      } catch (t: Throwable) {
        updateImage(item, isLoading = false, image = Image.createUnavailable(item.image.type))
      }
    }
  }

  fun loadMissingTranslation(item: MyMoviesItem) {
    if (item.translation != null || settingsRepository.language == DEFAULT_LANGUAGE) return
    if (!loadingTranslations.add(item.movie.tmdbId)) return
    viewModelScope.launch {
      try {
        val translation = loadMoviesCase.loadTranslation(item.movie, false)

        fun translate(row: MyMoviesItem) = if (row isSameAs item) row.copy(translation = translation) else row

        itemsState.value = itemsState.value?.map { row ->
          row.recentsSection?.let { MyMoviesItem.createRecentsSection(it.items.map(::translate)) } ?: translate(row)
        }
      } catch (error: Throwable) {
        Timber.e(error)
      } finally {
        loadingTranslations.remove(item.movie.tmdbId)
      }
    }
  }

  private fun updateImage(
    item: MyMoviesItem,
    isLoading: Boolean,
    image: Image = item.image,
  ) {
    itemsState.value = itemsState.value?.map {
      if (it isSameAs item) it.copy(isLoading = isLoading, image = image) else it
    }
  }

  private fun CoroutineScope.toListItemAsync(
    itemType: Type,
    movie: Movie,
    dateFormat: DateTimeFormatter,
    type: ImageType = POSTER,
    userRating: UserRating?,
    sortOrder: SortOrder?,
    spoilers: SpoilersSettings,
    watchFormat: DateTimeFormatter? = null,
  ) = async {
    val image = loadMoviesCase.findCachedImage(movie, type)
    val translation = loadMoviesCase.loadTranslation(movie, true)
    MyMoviesItem(
      type = itemType,
      header = null,
      recentsSection = null,
      movie = movie,
      image = image,
      isLoading = false,
      translation = translation,
      userRating = userRating?.rating,
      watchFormat = watchFormat,
      dateFormat = dateFormat,
      sortOrder = sortOrder,
      spoilers = MyMoviesItem.Spoilers(
        isSpoilerHidden = spoilers.isMyMoviesHidden,
        isSpoilerRatingsHidden = spoilers.isMyMoviesRatingsHidden,
        isSpoilerTapToReveal = spoilers.isTapToReveal,
      ),
    )
  }

  private fun onEvent(event: EventSync) =
    when (event) {
      is MdbListSyncSuccess -> loadMovies()
      is MdbListSyncError -> loadMovies()
      is MdbListSyncAuthError -> loadMovies()
      is ReloadData -> loadMovies()
      else -> Unit
    }

  val uiState = combine(
    itemsState,
    itemsUpdateState,
    layout.mode,
    showEmptyViewState,
  ) { s1, s2, s3, s4 ->
    MyMoviesUiState(
      items = s1,
      resetScroll = s2,
      viewMode = s3,
      showEmptyView = s4,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = MyMoviesUiState(),
  )
}
