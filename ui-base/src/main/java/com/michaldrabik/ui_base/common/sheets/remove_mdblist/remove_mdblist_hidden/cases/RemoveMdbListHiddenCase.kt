package com.michaldrabik.ui_base.common.sheets.remove_mdblist.remove_mdblist_hidden.cases

import com.michaldrabik.ui_base.common.sheets.remove_mdblist.RemoveMdbListBottomSheet.Mode
import com.michaldrabik.ui_base.mdblist.MdbListCollection
import com.michaldrabik.ui_model.IdTmdb
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class RemoveMdbListHiddenCase @Inject constructor(
  private val collection: MdbListCollection,
) {

  suspend fun removeMdbListHidden(
    tmdbIds: List<IdTmdb>,
    mode: Mode,
  ) {
    require(mode == Mode.SHOW)
    collection.changeStatus(tmdbIds.map { it.id }, onHold = null)
  }
}
