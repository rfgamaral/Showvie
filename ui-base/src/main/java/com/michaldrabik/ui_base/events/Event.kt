package com.michaldrabik.ui_base.events

import androidx.annotation.StringRes
import com.michaldrabik.ui_model.RatingPrompt

sealed class Event

object ReloadData : Event()

data class RatingRemindersChanged(
  val rated: List<RatingPrompt> = emptyList(),
) : Event()

// MDBList Sync

object MdbListConnected : Event()

object MdbListStatusLocal : Event()

object MdbListSyncSuccess : Event()

object MdbListSyncError : Event()

object MdbListSyncAuthError : Event()

data class MdbListSyncResult(
  @StringRes val message: Int,
  val isError: Boolean = false,
) : Event()

// MDBList Instant Sync

data class MdbListQuickSyncSuccess(
  val count: Int,
) : Event()

object MdbListListQuickSyncSuccess : Event()

// Shows, Movies Sync

data class ShowsMoviesSyncComplete(
  val count: Int,
) : Event()
