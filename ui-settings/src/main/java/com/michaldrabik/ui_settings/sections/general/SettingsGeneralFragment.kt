package com.michaldrabik.ui_settings.sections.general

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jakewharton.processphoenix.ProcessPhoenix
import com.michaldrabik.common.Config
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.common.AppCountry
import com.michaldrabik.ui_base.dates.AppDateFormat
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_model.Settings
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.databinding.DialogTrackingHeaderBinding
import com.michaldrabik.ui_settings.databinding.FragmentSettingsGeneralBinding
import com.michaldrabik.ui_settings.helpers.AppLanguage
import com.michaldrabik.ui_settings.helpers.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import java.text.Collator

@AndroidEntryPoint
class SettingsGeneralFragment : BaseFragment<SettingsGeneralViewModel>(R.layout.fragment_settings_general) {

  override val viewModel by viewModels<SettingsGeneralViewModel>()
  private val binding by viewBinding(FragmentSettingsGeneralBinding::bind)

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
    launchAndRepeatStarted(
      { viewModel.uiState.collect { render(it) } },
      doAfterLaunch = { viewModel.loadSettings() },
    )
  }

  private fun setupView() {
    with(binding) {
      settingsTabletColumns.visibleIf(isTablet)

      settingsIncludeSpecials.onClick {
        viewModel.enableSpecialSeasons(!settingsIncludeSpecialsSwitch.isChecked)
      }
      settingsStreamingsEnabled.onClick {
        viewModel.enableStreamings(!settingsStreamingsEnabledSwitch.isChecked)
      }
    }
  }

  private fun render(uiState: SettingsGeneralUiState) {
    with(binding) {
      with(uiState) {
        settingsRecentShowsAmount.onClick { showRecentShowsDialog(settings) }

        renderTracking(tracking)
        settingsStreamingsEnabledSwitch.isChecked = streamingsEnabled

        renderSettings(settings)
        renderLanguage(language)
        renderCountry(country)
        renderTheme(theme)
        renderDateFormat(dateFormat, language)
        renderTabletColumns(tabletColumns)

        if (restartApp) restartApp()
      }
    }
  }

  private fun renderTracking(tracking: TrackingMode) {
    val media = listOf(
      (if (tracking.both) tracking else TrackingMode.SHOWS_FIRST) to R.string.textTrackBoth,
      TrackingMode.SHOWS_ONLY to R.string.textTrackShowsOnly,
      TrackingMode.MOVIES_ONLY to R.string.textTrackMoviesOnly,
    )
    val tabs = listOf(TrackingMode.SHOWS_FIRST to R.string.textShows, TrackingMode.MOVIES_FIRST to R.string.textMovies)
    with(binding) {
      val selected = media.indexOfFirst { it.first == tracking }
      settingsTrackingModeValue.setText(media[selected].second)
      settingsTrackingMode.onClick { showTrackingDialog(R.string.textSettingsTrackingMode, media, selected) }
      settingsFirstTab.visibleIf(tracking.both)
      if (tracking.both) {
        val first = tabs.indexOfFirst { it.first == tracking }
        settingsFirstTabValue.setText(tabs[first].second)
        settingsFirstTab.onClick { showTrackingDialog(R.string.textSettingsFirstTab, tabs, first) }
      }
      settingsIncludeSpecials.visibleIf(tracking != TrackingMode.MOVIES_ONLY)
    }
  }

  private fun showTrackingDialog(
    @StringRes title: Int,
    options: List<Pair<TrackingMode, Int>>,
    selected: Int,
  ) {
    val header = DialogTrackingHeaderBinding.inflate(layoutInflater)
    header.title.setText(title)
    var choice = selected
    val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setCustomTitle(header.root)
      .setSingleChoiceItems(options.map { getString(it.second) }.toTypedArray(), selected, null)
      .setNegativeButton(R.string.textCancel, null)
      .setPositiveButton(R.string.textSettingsApplyRestart) { _, _ ->
        viewModel.setTrackingMode(options[choice].first)
      }.show()
    val applyButton = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
    applyButton.isEnabled = false
    dialog.listView.setOnItemClickListener { _, _, index, _ ->
      choice = index
      applyButton.isEnabled = choice != selected
    }
  }

  private fun renderSettings(settings: Settings?) {
    if (settings == null) return
    with(binding) {
      settingsIncludeSpecialsSwitch.isChecked = settings.specialSeasonsEnabled
    }
  }

  private fun renderLanguage(language: AppLanguage) {
    with(binding) {
      settingsLanguageValue.setText(language.displayName)
      settingsLanguage.onClick { showLanguageDialog(language) }
    }
  }

  private fun renderTabletColumns(columns: Int) {
    with(binding) {
      settingsTabletColumnsValue.text = columns.toString()
      settingsTabletColumns.onClick {
        showTabletColumnsDialog(columns)
      }
    }
  }

  private fun renderCountry(country: AppCountry?) {
    if (country == null) return
    with(binding) {
      settingsCountryValue.text = country.displayName
      settingsCountry.onClick { showCountryDialog(country) }
    }
  }

  private fun renderTheme(theme: AppTheme) {
    with(binding) {
      settingsThemeValue.setText(theme.displayName)
      settingsTheme.onClick { showThemeDialog(theme) }
    }
  }

  private fun renderDateFormat(
    format: AppDateFormat?,
    language: AppLanguage,
  ) {
    if (format == null) return
    with(binding) {
      settingsDateFormatValue.text = DateFormatProvider
        .loadSettingsFormat(format, language.code)
        .format(nowUtc().toLocalZone())
      settingsDateFormat.onClick { showDateFormatDialog(format, language) }
    }
  }

  private fun showLanguageDialog(language: AppLanguage) {
    val options = AppLanguage.values()
    val selected = options.indexOf(language)

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(options.map { getString(it.displayName) }.toTypedArray(), selected) { dialog, index ->
        if (index != selected) {
          viewModel.setLanguage(options[index])
        }
        dialog.dismiss()
      }.show()
  }

  private fun showTabletColumnsDialog(columns: Int) {
    val options = arrayOf(1, 2)
    val selected = options.indexOf(columns)
    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(options.map { it.toString() }.toTypedArray(), selected) { dialog, index ->
        if (index != selected) {
          viewModel.setTabletColumns(options[index])
        }
        dialog.dismiss()
      }.show()
  }

  private fun showCountryDialog(country: AppCountry) {
    val options = AppCountry.entries.sortedWith(compareBy(Collator.getInstance()) { it.displayName })
    val selected = options.indexOf(country)

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(options.map { it.displayName }.toTypedArray(), selected) { dialog, index ->
        if (index != selected) {
          viewModel.setCountry(options[index])
        }
        dialog.dismiss()
      }.show()
  }

  private fun showThemeDialog(theme: AppTheme) {
    val options = AppTheme.entries
    val selected = options.indexOf(theme)

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(options.map { getString(it.displayName) }.toTypedArray(), selected) { dialog, index ->
        dialog.dismiss()
        if (index != selected) {
          viewModel.setTheme(options[index], requireAppContext())
        }
      }.show()
  }

  private fun showDateFormatDialog(
    format: AppDateFormat,
    language: AppLanguage,
  ) {
    val options = AppDateFormat.values()
    val selected = options.indexOf(format)

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog_SmallText)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(
        options
          .map {
            DateFormatProvider.loadSettingsFormat(it, language.code).format(nowUtc().toLocalZone())
          }.toTypedArray(),
        selected,
      ) { dialog, index ->
        if (index != selected) {
          viewModel.setDateFormat(options[index], requireAppContext())
        }
        dialog.dismiss()
      }.show()
  }

  private fun showRecentShowsDialog(settings: Settings?) {
    if (settings == null) return

    val options = Config.MY_SHOWS_RECENTS_OPTIONS.map { it.toString() }.toTypedArray()
    val default = options.indexOf(settings.myRecentsAmount.toString())

    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(options, default) { dialog, index ->
        viewModel.setRecentShowsAmount(options[index].toInt())
        dialog.dismiss()
      }.show()
  }

  private fun restartApp() {
    try {
      ProcessPhoenix.triggerRebirth(requireAppContext())
    } catch (error: Throwable) {
      Runtime.getRuntime().exit(0)
    }
  }
}
