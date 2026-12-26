package com.michaldrabik.ui_base.common.sheets.context_menu.show.cases

import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncManager
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Show
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject

@ViewModelScoped
class ShowContextMenuPinnedCase @Inject constructor(
  private val quickSyncManager: QuickSyncManager,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val onHoldItemsRepository: OnHoldItemsRepository,
) {

  suspend fun addToTopPinned(tmdbId: IdTmdb) {
    val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdbId))
    if (onHoldItemsRepository.isOnHold(show)) {
      onHoldItemsRepository.removeItem(show)
      withContext(NonCancellable) { quickSyncManager.scheduleStatus(show.tmdbId, onHold = false, remove = true) }
    }
    pinnedItemsRepository.addPinnedItem(show)
  }

  fun removeFromTopPinned(tmdbId: IdTmdb) {
    val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdbId))
    pinnedItemsRepository.removePinnedItem(show)
  }
}
