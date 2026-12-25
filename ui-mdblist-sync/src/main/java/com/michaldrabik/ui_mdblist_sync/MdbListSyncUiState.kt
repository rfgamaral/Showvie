package com.michaldrabik.ui_mdblist_sync

import com.michaldrabik.ui_base.mdblist.UploadReview
import java.time.format.DateTimeFormatter

data class MdbListSyncUiState(
  val isProgress: Boolean = false,
  val progressStatus: String = "",
  val isAuthorized: Boolean = false,
  val lastMdbListSyncTimestamp: Long = 0L,
  val isOnline: Boolean = true,
  val pending: Boolean = false,
  val error: Int? = null,
  val review: UploadReview? = null,
  val dateFormat: DateTimeFormatter? = null,
)
