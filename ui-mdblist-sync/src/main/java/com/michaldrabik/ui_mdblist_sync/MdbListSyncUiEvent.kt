package com.michaldrabik.ui_mdblist_sync

import com.michaldrabik.ui_base.utilities.events.Event

sealed class MdbListSyncUiEvent<T>(
  action: T,
) : Event<T>(action) {

  data object Finish : MdbListSyncUiEvent<Unit>(Unit)
}
