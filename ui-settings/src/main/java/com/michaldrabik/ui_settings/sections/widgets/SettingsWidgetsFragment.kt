package com.michaldrabik.ui_settings.sections.widgets

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_model.WidgetTheme
import com.michaldrabik.ui_settings.R
import com.michaldrabik.ui_settings.databinding.FragmentSettingsWidgetsBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsWidgetsFragment : BaseFragment<SettingsWidgetsViewModel>(R.layout.fragment_settings_widgets) {

  override val viewModel by viewModels<SettingsWidgetsViewModel>()
  private val binding by viewBinding(FragmentSettingsWidgetsBinding::bind)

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
      settingsWidgetsTheme.onClick {
        showOptions(WidgetTheme.entries, viewModel.uiState.value.theme, ::themeName, viewModel::setTheme)
      }
      settingsWidgetsTransparency.onClick {
        showOptions(
          listOf(0, 25, 50, 75, 100),
          viewModel.uiState.value.transparency,
          ::transparencyName,
          viewModel::setTransparency,
        )
      }
      settingsWidgetsLabels.onClick {
        viewModel.enableWidgetsTitles(!settingsWidgetsLabelsSwitch.isChecked)
      }
    }
  }

  private fun themeName(theme: WidgetTheme) =
    when (theme) {
      WidgetTheme.DARK -> getString(R.string.textThemeDark)
      WidgetTheme.LIGHT -> getString(R.string.textThemeLight)
      WidgetTheme.SYSTEM -> getString(R.string.textThemeSystem)
    }

  private fun transparencyName(percent: Int) = if (percent == 0) getString(R.string.textWidgetOpaque) else "$percent%"

  private fun <T> showOptions(
    options: List<T>,
    current: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
  ) {
    val selected = options.indexOf(current)
    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setSingleChoiceItems(options.map(label).toTypedArray(), selected) { dialog, index ->
        if (index != selected) onSelected(options[index])
        dialog.dismiss()
      }.show()
  }

  private fun render(uiState: SettingsWidgetsUiState) {
    with(binding) {
      settingsWidgetsThemeValue.text = themeName(uiState.theme)
      settingsWidgetsTransparencyValue.text = transparencyName(uiState.transparency)
      settingsWidgetsLabelsSwitch.isChecked = uiState.showLabel
    }
  }
}
