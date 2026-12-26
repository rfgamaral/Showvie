package com.michaldrabik.ui_show

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.errors.ErrorHelper
import com.michaldrabik.common.errors.ShowlyError.CoroutineCancellation
import com.michaldrabik.common.errors.ShowlyError.ResourceNotFoundError
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.Logger
import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet
import com.michaldrabik.ui_base.common.shows.ShowMembershipCase
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.ReloadData
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.combine
import com.michaldrabik.ui_base.utilities.extensions.launchDelayed
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_base.viewmodel.ChannelsDelegate
import com.michaldrabik.ui_base.viewmodel.DefaultChannelsDelegate
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType.FANART
import com.michaldrabik.ui_model.RatingState
import com.michaldrabik.ui_model.Show
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_model.Translation
import com.michaldrabik.ui_model.UserRating
import com.michaldrabik.ui_show.ShowDetailsEvent.Finish
import com.michaldrabik.ui_show.ShowDetailsEvent.RemoveFromMdbList
import com.michaldrabik.ui_show.ShowDetailsUiState.FollowedState
import com.michaldrabik.ui_show.cases.ShowDetailsHiddenCase
import com.michaldrabik.ui_show.cases.ShowDetailsListsCase
import com.michaldrabik.ui_show.cases.ShowDetailsMainCase
import com.michaldrabik.ui_show.cases.ShowDetailsTranslationCase
import com.michaldrabik.ui_show.helpers.ShowDetailsMeta
import com.michaldrabik.ui_show.sections.ratings.cases.ShowDetailsRatingCase
import com.michaldrabik.ui_show.sections.seasons.helpers.SeasonsCache
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@SuppressLint("StaticFieldLeak")
@HiltViewModel
class ShowDetailsViewModel @Inject constructor(
  private val mainCase: ShowDetailsMainCase,
  private val translationCase: ShowDetailsTranslationCase,
  private val ratingsCase: ShowDetailsRatingCase,
  private val hiddenCase: ShowDetailsHiddenCase,
  private val membership: ShowMembershipCase,
  private val listsCase: ShowDetailsListsCase,
  private val settingsRepository: SettingsRepository,
  private val userManager: MdbListSession,
  private val seasonsCache: SeasonsCache,
  private val imagesProvider: ShowImagesProvider,
  private val eventsManager: EventsManager,
) : ViewModel(),
  ChannelsDelegate by DefaultChannelsDelegate() {

  private lateinit var show: Show

  private val _parentEvents = MutableSharedFlow<ShowDetailsEvent<*>>(extraBufferCapacity = 1)
  val parentEvents = _parentEvents.asSharedFlow()

  private val showState = MutableStateFlow<Show?>(null)
  private val showLoadingState = MutableStateFlow<Boolean?>(null)
  private val imageState = MutableStateFlow<Image?>(null)
  private val followedState = MutableStateFlow<FollowedState?>(null)
  private val ratingState = MutableStateFlow<RatingState?>(null)
  private val translationState = MutableStateFlow<Translation?>(null)
  private val listsCountState = MutableStateFlow(0)
  private val spoilersState = MutableStateFlow<SpoilersSettings?>(null)
  private val metaState = MutableStateFlow<ShowDetailsMeta?>(null)

  val parentShowState = showState.asStateFlow()
  val parentFollowedState = followedState.asStateFlow()

  init {
    viewModelScope.launch {
      eventsManager.events.collect { if (it is ReloadData) loadUserRating() }
    }
  }

  fun loadDetails(id: IdTmdb) {
    viewModelScope.launch {
      val progressJob = launchDelayed(700) {
        showLoadingState.value = true
      }
      try {
        show = mainCase.loadDetails(id)

        val isSignedIn = userManager.isAuthorized()
        loadMembership()

        progressJob.cancel()

        showState.value = show
        showLoadingState.value = false
        ratingState.value = RatingState(rateLoading = false)
        spoilersState.value = settingsRepository.spoilers.getAll()
        metaState.value = ShowDetailsMeta(
          isSignedIn = isSignedIn,
        )

        loadBackgroundImage(show)
        loadListsCount(show)
        loadUserRating()
        launch { loadTranslation(show) }
      } catch (error: Throwable) {
        Timber.e(error)
        progressJob.cancel()
        when (ErrorHelper.parse(error)) {
          is CoroutineCancellation -> {
            rethrowCancellation(error)
          }
          is ResourceNotFoundError -> {
            // Malformed MdbList data or duplicate show.
            messageChannel.send(MessageEvent.Info(R.string.errorMalformedShow))
            Logger.record(error, "ShowDetailsViewModel::loadDetails(${id.id})")
          }
          else -> {
            messageChannel.send(MessageEvent.Error(R.string.errorCouldNotLoadShow))
            Logger.record(error, "ShowDetailsViewModel::loadDetails(${id.id})")
          }
        }
      }
    }
  }

  private fun loadBackgroundImage(show: Show? = null) {
    viewModelScope.launch {
      try {
        val backgroundImage = imagesProvider.loadRemoteImage(show ?: this@ShowDetailsViewModel.show, FANART)
        imageState.value = backgroundImage
      } catch (error: Throwable) {
        imageState.value = Image.createUnavailable(FANART)
        Timber.e(error)
        rethrowCancellation(error)
      }
    }
  }

  private suspend fun loadTranslation(show: Show) {
    try {
      translationCase.loadTranslation(show)?.let {
        translationState.value = it
      }
    } catch (error: Throwable) {
      Timber.e(error)
      rethrowCancellation(error)
    }
  }

  fun loadListsCount(show: Show? = null) {
    viewModelScope.launch {
      val count = listsCase.getListsCount(show ?: this@ShowDetailsViewModel.show)
      listsCountState.value = count
    }
  }

  fun loadUserRating() {
    viewModelScope.launch {
      try {
        ratingState.value = RatingState(rateLoading = true)
        val rating = ratingsCase.loadRating(show)
        ratingState.value =
          RatingState(rateLoading = false, userRating = rating ?: UserRating.EMPTY)
      } catch (error: Throwable) {
        ratingState.value = RatingState(rateLoading = false)
        rethrowCancellation(error)
      }
    }
  }

  private suspend fun loadMembership() {
    followedState.value = FollowedState(
      isMyShows = membership.isMyShows(show),
      isWatchlist = membership.isWatchlist(show),
      isHidden = hiddenCase.isHidden(show),
    )
  }

  fun refreshMembership() {
    viewModelScope.launch { loadMembership() }
  }

  suspend fun watchlistAddition() = membership.watchlistAddition(show)

  private fun seasons() = seasonsCache.loadSeasons(show.ids.tmdb).orEmpty().map { it.season }

  fun addFollowedShow(includeWatchlist: Boolean) =
    changeMembership {
      membership.addToMyShows(show, seasons(), includeWatchlist)
    }

  fun addWatchlistShow() =
    changeMembership {
      membership.addToWatchlist(show, seasons())
    }

  fun addHiddenShow() {
    val action = if (followedState.value?.isWatchlist == true) {
      R.id.actionShowDetailsFragmentToRemoveMdbListWatchlist
    } else {
      null
    }
    changeMembership(action) {
      hiddenCase.addToHidden(show, removeLocalData = !seasonsCache.areSeasonsLocal(show.ids.tmdb))
    }
  }

  fun removeFromMyShows() =
    changeMembership(R.id.actionShowDetailsFragmentToRemoveMdbListProgress) {
      membership.removeFromMyShows(show, removeLocalData = !seasonsCache.areSeasonsLocal(show.ids.tmdb))
    }

  fun removeFromWatchlist() =
    changeMembership(R.id.actionShowDetailsFragmentToRemoveMdbListWatchlist) {
      membership.removeFromWatchlist(show)
    }

  fun removeFromHidden() =
    changeMembership(R.id.actionShowDetailsFragmentToRemoveMdbListHidden) {
      hiddenCase.removeFromHidden(show)
    }

  private fun changeMembership(
    removalAction: Int? = null,
    change: suspend () -> Unit,
  ) {
    viewModelScope.launch {
      if (!checkSeasonsLoaded()) return@launch
      change()
      loadMembership()
      val removeProgress = removalAction == R.id.actionShowDetailsFragmentToRemoveMdbListProgress
      if (removeProgress && !membership.hasHistory(show)) return@launch
      if (removalAction != null && userManager.isAuthorized() && settingsRepository.load().mdbListQuickRemoveEnabled) {
        eventChannel.send(RemoveFromMdbList(removalAction, RemoveMdbListBottomSheet.Mode.SHOW, listOf(show.ids.tmdb)))
      }
    }
  }

  fun removeMalformedShow(id: IdTmdb) {
    viewModelScope.launch {
      try {
        mainCase.removeMalformedShow(id)
      } catch (error: Throwable) {
        Timber.e(error)
        rethrowCancellation(error)
      } finally {
        eventChannel.send(Finish)
      }
    }
  }

  fun refreshSeasons() {
    viewModelScope.launch {
      _parentEvents.emit(ShowDetailsEvent.RefreshSeasons)
    }
  }

  private suspend fun checkSeasonsLoaded(): Boolean {
    if (!seasonsCache.hasSeasons(show.ids.tmdb)) {
      messageChannel.send(MessageEvent.Info(R.string.errorSeasonsNotLoaded))
      return false
    }
    return true
  }

  override fun onCleared() {
    if (this::show.isInitialized) {
      seasonsCache.clear(show.ids.tmdb)
    }
    super.onCleared()
  }

  val uiState = combine(
    showState,
    showLoadingState,
    imageState,
    followedState,
    ratingState,
    translationState,
    listsCountState,
    metaState,
    spoilersState,
  ) { s1, s2, s3, s4, s5, s6, s7, s8, s9 ->
    ShowDetailsUiState(
      show = s1,
      showLoading = s2,
      image = s3,
      followedState = s4,
      ratingState = s5,
      translation = s6,
      listsCount = s7,
      meta = s8,
      spoilers = s9,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = ShowDetailsUiState(),
  )
}
