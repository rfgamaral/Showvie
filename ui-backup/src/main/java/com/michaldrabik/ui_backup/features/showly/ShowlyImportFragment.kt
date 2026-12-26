package com.michaldrabik.ui_backup.features.showly

import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import com.michaldrabik.ui_backup.R
import com.michaldrabik.ui_backup.databinding.FragmentBackupImportBinding
import com.michaldrabik.ui_backup.features.showly.ShowlyImportViewModel.State
import com.michaldrabik.ui_base.BaseFragment
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_base.utilities.extensions.doOnApplyWindowInsets
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
internal class ShowlyImportFragment : BaseFragment<ShowlyImportViewModel>(R.layout.fragment_backup_import) {

  override val viewModel by viewModels<ShowlyImportViewModel>()
  private val binding by viewBinding(FragmentBackupImportBinding::bind)
  private val picker = registerForActivityResult(OpenDocument()) { uri -> uri?.let(viewModel::read) }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    binding.root.doOnApplyWindowInsets { root, insets, padding, _ ->
      val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
      root.updatePadding(top = padding.top + bars.top, bottom = padding.bottom + bars.bottom)
    }
    binding.toolbar.setNavigationOnClickListener { findNavControl()?.popBackStack() }
    binding.importButton.onClick {
      when (val state = viewModel.uiState.value) {
        State.Idle, State.Invalid -> picker.launch(
          arrayOf("application/json", "text/plain", "application/octet-stream"),
        )
        is State.Review -> if (state.plan.count > 0) viewModel.confirm() else findNavControl()?.popBackStack()
        is State.Complete -> findNavControl()?.popBackStack()
        else -> Unit
      }
    }
    launchAndRepeatStarted({ viewModel.uiState.collect(::render) })
  }

  private fun render(state: State) {
    with(binding) {
      val busy = state is State.Importing || state == State.Reading
      root.keepScreenOn = busy
      progressBar.visibleIf(busy)
      importButton.visibleIf(!busy, gone = false)
      importButton.isEnabled = !busy
      when (state) {
        State.Idle, State.Invalid -> {
          titleText.setText(R.string.showlyImportTitle)
          descriptionText.setText(if (state == State.Invalid) R.string.showlyInvalid else R.string.showlyInstructions)
          importButton.setText(R.string.showlySelectFile)
        }
        State.Reading -> {
          titleText.setText(R.string.showlyImportTitle)
          descriptionText.setText(R.string.showlyReading)
        }
        is State.Review -> {
          val empty = state.plan.count == 0
          titleText.setText(if (empty) R.string.showlyNothing else R.string.showlyReview)
          descriptionText.text = buildString {
            if (state.retry) appendLine(getString(R.string.showlyFailed)).appendLine()
            append(summary(state.plan))
            if (!empty) append("\n\n").append(getString(R.string.showlyConfirm))
          }
          importButton.setText(if (empty) R.string.showlyDone else R.string.textBackupImport)
        }
        is State.Importing -> {
          titleText.setText(R.string.showlyImporting)
          descriptionText.text = when {
            state.total == 0 -> getString(R.string.showlyPreparing)
            state.done == state.total -> getString(R.string.showlySaving)
            else -> getString(R.string.showlyProgress, state.done, state.total)
          }
        }
        is State.Complete -> {
          titleText.setText(R.string.showlyComplete)
          descriptionText.text = summary(state.plan)
          importButton.setText(R.string.showlyDone)
          (requireContext().applicationContext as WidgetsProvider).requestAllWidgetsUpdate()
        }
      }
    }
  }

  private fun summary(plan: ShowlyImportPlan) =
    buildList {
      fun row(
        label: Int,
        count: Int,
      ) {
        if (count > 0) add(getString(label, count))
      }
      row(R.string.showlyShows, plan.shows.size)
      row(R.string.showlyMovies, plan.movies.size)
      row(R.string.showlyWatches, plan.episodes.size)
      row(R.string.showlyWatchlist, plan.savedShows.size + plan.savedMovies.size)
      row(R.string.showlyHidden, plan.hiddenShows.size + plan.hiddenMovies.size)
      row(R.string.showlyPinned, plan.pinnedShows.size + plan.pinnedMovies.size)
      row(R.string.showlyOnHold, plan.onHold.size)
      row(R.string.showlyRatings, plan.ratings.size)
      row(R.string.showlyLists, plan.lists.size)
      row(R.string.showlyItems, plan.lists.sumOf { it.items.size })
      row(R.string.showlyExisting, plan.existing)
      if (plan.skipped.isNotEmpty()) {
        add("")
        row(R.string.showlySkipped, plan.skipped.size)
        addAll(plan.skipped)
      }
      if (isEmpty()) add(getString(R.string.showlyEmpty))
    }.joinToString("\n")
}
