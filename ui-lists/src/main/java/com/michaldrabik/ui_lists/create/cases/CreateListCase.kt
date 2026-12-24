package com.michaldrabik.ui_lists.create.cases

import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.ListsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.MdbListListQuickSyncSuccess
import com.michaldrabik.ui_base.events.MdbListQuickSyncSuccess
import com.michaldrabik.ui_model.CustomList
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject

@ViewModelScoped
class CreateListCase @Inject constructor(
  private val remote: MdbListApi,
  private val lists: ListsRepository,
  private val settings: SettingsRepository,
  private val session: MdbListSession,
  private val events: EventsManager,
) {
  suspend fun createList(
    name: String,
    description: String?,
  ): CustomList {
    val result = if (quickSync()) remote.postCreateList(name.trim()) else null
    val list = lists.createList(name, description, result?.id, result?.slug)
    if (result != null) events.sendEvent(MdbListListQuickSyncSuccess)
    return list
  }

  suspend fun updateList(list: CustomList): CustomList {
    val id = list.idMdbList
    val saved = if (id != null && quickSync()) remote.postUpdateList(id, list.name.trim()) else null
    val updated = lists.updateList(list.id, id, saved?.slug, list.name.trim(), list.description)
    if (saved != null) events.sendEvent(MdbListQuickSyncSuccess(1))
    return updated
  }

  private suspend fun quickSync() = session.isAuthorized() && settings.load().mdbListQuickSyncEnabled
}
