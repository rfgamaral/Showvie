package com.michaldrabik.ui_movie

import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.Style
import android.icu.util.ULocale
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.common.extensions.dateFromMillis
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.repository.movies.MyMoviesRepository.Play
import com.michaldrabik.ui_base.BaseBottomSheetFragment
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.requireString
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_movie.databinding.ItemMoviePlayBinding
import com.michaldrabik.ui_movie.databinding.ViewMovieHistoryBinding
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_OPTIONS
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_TITLE
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS
import javax.inject.Inject

@AndroidEntryPoint
class MovieHistoryBottomSheet : BaseBottomSheetFragment(R.layout.view_movie_history) {

  companion object {
    const val REQUEST_HISTORY = "REQUEST_MOVIE_HISTORY"
  }

  @Inject lateinit var dateFormatProvider: DateFormatProvider

  private val viewModel by viewModels<MovieHistoryViewModel>()
  private val binding by viewBinding(ViewMovieHistoryBinding::bind)

  override fun getTheme(): Int = R.style.CustomBottomSheetDialog

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    binding.close.onClick { closeSheet() }
    launchAndRepeatStarted({ viewModel.uiState.collect { render(it) } })
  }

  private fun render(state: MovieHistoryViewModel.State) {
    val plays = state.plays ?: return
    val dates = plays.map { it.watchedAt }.toLongArray()
    setFragmentResult(REQUEST_HISTORY, bundleOf(ARG_OPTIONS to dates))
    if (plays.size < 2) {
      closeSheet()
      return
    }
    isCancelable = state.removing == null
    binding.close.isEnabled = isCancelable
    binding.error.visibleIf(state.error)
    binding.title.text = getString(R.string.textMovieHistory, plays.size)
    binding.plays.removeAllViews()
    val formatter = dateFormatProvider.loadFullHourFormat()
    val time = dateFormatProvider.loadTimeFormat()
    val today = LocalDate.now()
    val relative = RelativeDateTimeFormatter.getInstance(
      ULocale.forLocale(resources.configuration.locales[0]),
      null,
      Style.LONG,
      DisplayContext.CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE,
    )
    for (play in plays) {
      val local = dateFromMillis(play.watchedAt).toLocalZone()
      val day = when (DAYS.between(local.toLocalDate(), today)) {
        0L -> relative.format(Direction.THIS, AbsoluteUnit.DAY)
        1L -> relative.format(Direction.LAST, AbsoluteUnit.DAY)
        in 2L..7L -> relative.format(Direction.LAST, AbsoluteUnit.valueOf(local.dayOfWeek.name))
        else -> null
      }
      val date = formatter.format(local)
      val row = ItemMoviePlayBinding.inflate(layoutInflater, binding.plays, false)
      row.date.text = if (day == null) date else relative.combineDateAndTime(day, time.format(local))
      val removing = play.id != null && play.id == state.removing
      row.progress.visibleIf(removing)
      row.remove.visibleIf(state.canRemove && play.id != null && !removing)
      row.remove.isEnabled = isCancelable
      row.remove.contentDescription = "${getString(R.string.textRemove)}, $date"
      row.remove.onClick { confirmRemoval(play, date) }
      binding.plays.addView(row.root)
    }
  }

  private fun confirmRemoval(
    play: Play,
    date: String,
  ) {
    MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
      .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
      .setTitle(R.string.textRemoveFromMdbList)
      .setMessage(getString(R.string.textRemoveMoviePlay, requireString(ARG_TITLE), date))
      .setNegativeButton(R.string.textCancel, null)
      .setPositiveButton(R.string.textRemove) { _, _ -> viewModel.remove(play) }
      .show()
  }
}
