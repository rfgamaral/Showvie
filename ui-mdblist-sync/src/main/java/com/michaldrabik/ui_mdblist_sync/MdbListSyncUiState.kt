package com.michaldrabik.ui_mdblist_sync

import java.time.format.DateTimeFormatter

data class MdbListSyncUiState(
  val isProgress: Boolean = false,
  val progressStatus: String = "",
  val isAuthorized: Boolean = false,
  val lastMdbListSyncTimestamp: Long = 0L,
  val dateFormat: DateTimeFormatter? = null,
)
