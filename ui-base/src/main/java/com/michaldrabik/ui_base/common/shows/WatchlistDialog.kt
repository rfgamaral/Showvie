package com.michaldrabik.ui_base.common.shows

import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_model.WatchlistAddition
import kotlinx.coroutines.launch

fun Fragment.requestAddToMyShows(
  preference: suspend () -> WatchlistAddition,
  add: (Boolean) -> Unit,
) {
  viewLifecycleOwner.lifecycleScope.launch {
    when (preference()) {
      WatchlistAddition.ALWAYS -> add(true)
      WatchlistAddition.NO -> add(false)
      WatchlistAddition.ASK -> MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialog)
        .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog))
        .setMessage(R.string.textAlsoAddToWatchlist)
        .setPositiveButton(R.string.textAddToBoth) { _, _ -> add(true) }
        .setNegativeButton(R.string.textMyShowsOnly) { _, _ -> add(false) }
        .show()
    }
  }
}
