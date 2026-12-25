package com.michaldrabik.ui_base.mdblist

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.michaldrabik.ui_base.R

fun Context.showUploadReview(review: UploadReview) {
  val counts = listOf(
    R.string.textMdbListUploadMovies to review.movies,
    R.string.textMdbListUploadEpisodes to review.episodes,
    R.string.textMdbListUploadWatchlist to review.watchlist,
    R.string.textMdbListUploadRatings to review.ratings,
    R.string.textMdbListUploadStatuses to review.statuses,
    R.string.textMdbListUploadLists to review.lists,
    R.string.textMdbListUploadItems to review.listItems,
  )
  val summary = counts.filter { it.second > 0 }.joinToString("\n") { (label, count) -> getString(label, count) }
  MaterialAlertDialogBuilder(this, R.style.AlertDialog)
    .setBackground(ContextCompat.getDrawable(this, R.drawable.bg_dialog))
    .setTitle(R.string.textMdbListUploadTitle)
    .setMessage(getString(R.string.textMdbListUploadMessage, summary))
    .setNegativeButton(R.string.textNotNow, null)
    .setPositiveButton(R.string.textMdbListUpload) { _, _ ->
      MdbListSyncWorker.scheduleOneOff(WorkManager.getInstance(this), review.confirmation)
    }.show()
}
