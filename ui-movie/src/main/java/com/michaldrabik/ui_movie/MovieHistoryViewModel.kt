package com.michaldrabik.ui_movie

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.movies.MyMoviesRepository
import com.michaldrabik.repository.movies.MyMoviesRepository.Play
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.ReloadData
import com.michaldrabik.ui_base.mdblist.MdbListAccount
import com.michaldrabik.ui_base.mdblist.MdbListHistory
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_MOVIE_ID
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class MovieHistoryViewModel @Inject constructor(
  savedState: SavedStateHandle,
  private val movies: MyMoviesRepository,
  private val settings: SettingsRepository,
  private val account: MdbListAccount,
  private val session: MdbListSession,
  private val history: MdbListHistory,
  private val network: NetworkStatusProvider,
  private val events: EventsManager,
) : ViewModel() {

  data class State(
    val plays: List<Play>? = null,
    val canRemove: Boolean = false,
    val removing: Long? = null,
    val error: Boolean = false,
  )

  private val movieId = IdTmdb(requireNotNull(savedState.get<Long>(ARG_MOVIE_ID)))
  private val state = MutableStateFlow(State())
  val uiState = combine(state, network.status) { current, online ->
    current.copy(canRemove = current.canRemove && online && session.isAuthorized())
  }

  init {
    viewModelScope.launch { load() }
  }

  private suspend fun load() {
    val movie = movies.load(movieId)
    val plays = when {
      movie == null -> emptyList()
      session.isAuthorized() -> movies.watchHistory(movie)
      else -> listOf(Play(movie.createdAt))
    }
    state.value = State(plays, settings.load().mdbListQuickRemoveEnabled)
  }

  fun remove(play: Play) {
    if (play.id == null || state.value.removing != null) return
    state.value = state.value.copy(removing = play.id, error = false)
    viewModelScope.launch {
      try {
        account.syncLock.withLock {
          check(session.isAuthorized() && network.isOnline() && settings.load().mdbListQuickRemoveEnabled)
          history.removeMoviePlay(movieId, play)
          load()
        }
        events.sendEvent(ReloadData)
      } catch (error: Exception) {
        rethrowCancellation(error)
        state.value = state.value.copy(removing = null, error = true)
      }
    }
  }
}
