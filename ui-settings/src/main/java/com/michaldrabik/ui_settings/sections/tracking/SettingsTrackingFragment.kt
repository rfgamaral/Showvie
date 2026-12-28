package com.michaldrabik.ui_settings.sections.tracking

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.common.Config
import com.michaldrabik.common.Mode
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_model.ProgressDateSelectionType
import com.michaldrabik.ui_model.ProgressDateSelectionType.ALWAYS_ASK
import com.michaldrabik.ui_model.ProgressDateSelectionType.NOW
import com.michaldrabik.ui_model.ProgressNextEpisodeType
import com.michaldrabik.ui_model.ProgressNextEpisodeType.LAST_WATCHED
import com.michaldrabik.ui_model.ProgressNextEpisodeType.OLDEST
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.WatchlistAddition
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.databinding.FragmentSettingsTrackingBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsTrackingFragment : BaseFragment<SettingsTrackingViewModel>(R.layout.fragment_settings_tracking) {

  override val viewModel by viewModels<SettingsTrackingViewModel>()
  private val binding by viewBinding(FragmentSettingsTrackingBinding::bind)

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      doAfterLaunch = { viewModel.loadSettings() },
    )
  }

  private fun render(uiState: SettingsTrackingUiState) {
    with(binding) {
      with(uiState) {
        renderRatingTypes(
          row = settingsQuickRatings,
          value = settingsQuickRatingsValue,
          title = R.string.textSettingsQuickRatingsTitle,
          selected = quickRatings,
          onChange = viewModel::setQuickRatings,
        )
        renderRatingTypes(
          row = settingsRatingReminders,
          value = settingsRatingRemindersValue,
          title = R.string.textSettingsRatingRemindersTitle,
          selected = ratingReminders,
          onChange = viewModel::setRatingReminders,
        )
        val shows = Mode.SHOWS in trackingMode.tabs
        settingsWatchlistAddition.visibleIf(shows)
        settingsProgressNext.visibleIf(shows)
        settingsUpcomingSection.visibleIf(shows)
        renderDateSelection(dateSelectionType)
        renderWatchlistAddition(watchlistAddition)
        renderProgressType(nextEpisodeType)
        renderProgressUpcoming(upcomingDays)
      }
    }
  }

  private fun renderRatingTypes(
    row: View,
    value: TextView,
    @StringRes title: Int,
    selected: Set<RatingType>,
    onChange: (Set<RatingType>) -> Unit,
  ) {
    val options = trackingMode.ratingTypes
    val labels = options.map { getString(it.label) }
    val checked = options.map { it in selected }
    value.text = when {
      checked.none { it } -> getString(R.string.textSettingsRatingOff)
      checked.all { it } -> getString(R.string.textSettingsRatingEverything)
      else -> labels.filterIndexed { index, _ -> checked[index] }.joinToString()
    }
    row.onClick {
      val changed = selected.toMutableSet()
      MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
        .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
        .setTitle(title)
        .setMultiChoiceItems(labels.toTypedArray(), checked.toBooleanArray()) { _, index, isChecked ->
          if (isChecked) changed += options[index] else changed -= options[index]
        }.setPositiveButton(R.string.textOk) { _, _ -> onChange(changed) }
        .show()
    }
  }

  private fun renderDateSelection(type: ProgressDateSelectionType) {
    with(binding) {
      settingsDateSelectionValue.text = when (type) {
        ALWAYS_ASK -> getString(R.string.textDateSelectionAsk)
        NOW -> getString(R.string.textDateSelectionNow)
      }
      settingsDateSelection.onClick { showDateSelectionTypeDialog(type) }
    }
  }

  private fun renderWatchlistAddition(value: WatchlistAddition) {
    val labels = WatchlistAddition.entries.map {
      when (it) {
        WatchlistAddition.ALWAYS -> getString(R.string.textAlways)
        WatchlistAddition.ASK -> getString(R.string.textAsk)
        WatchlistAddition.NO -> getString(R.string.textNo)
      }
    }
    binding.settingsWatchlistAdditionValue.text = labels[value.ordinal]
    binding.settingsWatchlistAddition.onClick {
      MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
        .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
        .setSingleChoiceItems(labels.toTypedArray(), value.ordinal) { dialog, index ->
          viewModel.setWatchlistAddition(WatchlistAddition.entries[index])
          dialog.dismiss()
        }.show()
    }
  }

  private fun renderProgressType(type: ProgressNextEpisodeType) {
    with(binding) {
      settingsProgressNextValue.text = when (type) {
        LAST_WATCHED -> getString(R.string.textNextEpisodeLastWatched)
        OLDEST -> getString(R.string.textNextEpisodeOldest)
      }
      settingsProgressNext.onClick { showProgressTypeDialog(type) }
    }
  }

  private fun renderProgressUpcoming(progressUpcomingDays: Long) {
    with(binding) {
      settingsUpcomingValue.text = if (progressUpcomingDays > 0L) {
        resources.getQuantityString(R.plurals.textDays, progressUpcomingDays.toInt(), progressUpcomingDays)
      } else {
        getString(R.string.textDisabled)
      }
      settingsUpcomingSection.onClick {
        showProgressUpcomingDialog(progressUpcomingDays)
      }
    }
  }

  private fun showDateSelectionTypeDialog(type: ProgressDateSelectionType) {
    val options = ProgressDateSelectionType.values()
    val displayOptions = options.map {
      val option = when (it) {
        ALWAYS_ASK -> R.string.textDateSelectionAsk
        NOW -> R.string.textDateSelectionNow
      }
      getString(option)
    }
    val selected = options.indexOf(type)

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(displayOptions.toTypedArray(), selected) { dialog, index ->
        if (index != selected) {
          viewModel.setDateSelectionType(options[index])
        }
        dialog.dismiss()
      }.show()
  }

  private fun showProgressTypeDialog(type: ProgressNextEpisodeType) {
    val options = ProgressNextEpisodeType.values()
    val displayOptions = options.map {
      val option = when (it) {
        LAST_WATCHED -> R.string.textNextEpisodeLastWatched
        OLDEST -> R.string.textNextEpisodeOldest
      }
      getString(option)
    }
    val selected = options.indexOf(type)

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(displayOptions.toTypedArray(), selected) { dialog, index ->
        if (index != selected) {
          viewModel.setProgressType(options[index])
        }
        dialog.dismiss()
      }.show()
  }

  private fun showProgressUpcomingDialog(days: Long) {
    val options = Config.PROGRESS_UPCOMING_OPTIONS
    val selected = options.indexOfFirst { it.toLong() == days }

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(
        options
          .map {
            if (it == 0) {
              getString(
                R.string.textDisabled,
              )
            } else {
              resources.getQuantityString(R.plurals.textDays, it, it)
            }
          }.toTypedArray(),
        selected,
      ) { dialog, index ->
        if (index != selected) {
          viewModel.setProgressUpcomingDays(options[index].toLong())
        }
        dialog.dismiss()
      }.show()
  }
}
