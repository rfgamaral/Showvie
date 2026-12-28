package com.michaldrabik.showly2.ui.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.Mode
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.repository.settings.SettingsRatingsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.settings.SettingsSpoilersRepository
import com.michaldrabik.showly2.ui.main.cases.MainInitialsCase
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_settings.sections.general.cases.SettingsGeneralMainCase
import com.michaldrabik.ui_settings.sections.tracking.ratingTypes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.reflect.KMutableProperty1
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(
  private val state: SavedStateHandle,
  private val settings: SettingsRepository,
  private val ratings: SettingsRatingsRepository,
  private val general: SettingsGeneralMainCase,
  private val initials: MainInitialsCase,
) : ViewModel() {

  enum class Step { WELCOME, TRACKING, RATINGS, SPOILERS, MDBLIST }

  enum class Save { IDLE, SAVING, DONE, ERROR }

  enum class Spoiler(
    val mode: Mode,
    vararg val preferences: KMutableProperty1<SettingsSpoilersRepository, Boolean>,
  ) {
    SHOW_DESCRIPTION(
      Mode.SHOWS,
      SettingsSpoilersRepository::isMyShowsHidden,
      SettingsSpoilersRepository::isWatchlistShowsHidden,
      SettingsSpoilersRepository::isHiddenShowsHidden,
      SettingsSpoilersRepository::isUncollectedShowsHidden,
    ),
    SHOW_RATING(
      Mode.SHOWS,
      SettingsSpoilersRepository::isMyShowsRatingsHidden,
      SettingsSpoilersRepository::isWatchlistShowsRatingsHidden,
      SettingsSpoilersRepository::isHiddenShowsRatingsHidden,
      SettingsSpoilersRepository::isUncollectedShowsRatingsHidden,
    ),
    MOVIE_DESCRIPTION(
      Mode.MOVIES,
      SettingsSpoilersRepository::isWatchlistMoviesHidden,
      SettingsSpoilersRepository::isHiddenMoviesHidden,
      SettingsSpoilersRepository::isUncollectedMoviesHidden,
    ),
    MOVIE_RATING(
      Mode.MOVIES,
      SettingsSpoilersRepository::isWatchlistMoviesRatingsHidden,
      SettingsSpoilersRepository::isHiddenMoviesRatingsHidden,
      SettingsSpoilersRepository::isUncollectedMoviesRatingsHidden,
    ),
    EPISODE_TITLE(Mode.SHOWS, SettingsSpoilersRepository::isEpisodesTitleHidden),
    EPISODE_IMAGE(Mode.SHOWS, SettingsSpoilersRepository::isEpisodesImageHidden),
    EPISODE_DESCRIPTION(Mode.SHOWS, SettingsSpoilersRepository::isEpisodesDescriptionHidden),
    EPISODE_RATING(Mode.SHOWS, SettingsSpoilersRepository::isEpisodesRatingHidden),
  }

  val saveState = MutableStateFlow(Save.IDLE)
  val language = initials.checkInitialLanguage()

  var step: Step
    get() = state["step"] ?: Step.WELCOME
    set(value) {
      state["step"] = value
    }

  var tracking: TrackingMode
    get() = state["tracking"] ?: settings.trackingMode
    set(value) {
      if (value.both) state["order"] = value
      state["tracking"] = value
    }

  val both: TrackingMode
    get() = state["order"] ?: settings.trackingMode.takeIf { it.both } ?: TrackingMode.SHOWS_FIRST

  fun isRated(
    type: RatingType,
    quick: Boolean,
  ): Boolean = state["rating:$quick:$type"] ?: ratings.isSelected(type, quick)

  fun toggleRating(
    type: RatingType,
    quick: Boolean,
  ) {
    state["rating:$quick:$type"] = !isRated(type, quick)
  }

  fun isHidden(field: Spoiler): Boolean = state[field.name] ?: field.preferences.all { it.get(settings.spoilers) }

  fun setHidden(
    field: Spoiler,
    hidden: Boolean,
  ) {
    state[field.name] = hidden
  }

  val canReveal: Boolean
    get() = Spoiler.entries.any { field ->
      field.mode in tracking.tabs &&
        (state[field.name] ?: field.preferences.any { it.get(settings.spoilers) })
    }

  var tapToReveal: Boolean
    get() = state["reveal"] ?: settings.spoilers.isTapToReveal
    set(value) {
      state["reveal"] = value
    }

  fun save(initial: Boolean) {
    if (saveState.value == Save.SAVING || saveState.value == Save.DONE) return
    saveState.value = Save.SAVING
    viewModelScope.launch {
      try {
        general.setTrackingMode(tracking)
        ratings.quickRatings = tracking.ratingTypes.filter { isRated(it, quick = true) }.toSet()
        ratings.reminders = tracking.ratingTypes.filter { isRated(it, quick = false) }.toSet()
        saveSpoilers()
        if (initial) initials.setInitialRun(false)
        saveState.value = Save.DONE
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        saveState.value = Save.ERROR
      }
    }
  }

  private fun saveSpoilers() {
    for (field in Spoiler.entries) {
      if (field.mode !in tracking.tabs) continue
      val hidden = state.get<Boolean>(field.name) ?: continue
      field.preferences.forEach { it.set(settings.spoilers, hidden) }
    }
    state.get<Boolean>("reveal")?.let { settings.spoilers.isTapToReveal = it }
  }
}
