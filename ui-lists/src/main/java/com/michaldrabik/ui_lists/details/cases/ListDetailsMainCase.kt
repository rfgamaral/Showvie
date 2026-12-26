package com.michaldrabik.ui_lists.details.cases

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.errors.ErrorHelper
import com.michaldrabik.common.errors.ShowlyError
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.CustomListItem
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.RankedItem
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.repository.ListsRepository
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_lists.details.recycler.ListDetailsItem
import com.michaldrabik.ui_model.CustomList
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.withContext
import javax.inject.Inject

@ViewModelScoped
class ListDetailsMainCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val localSource: LocalDataSource,
  private val remoteSource: MdbListApi,
  private val transactions: TransactionsProvider,
  private val listsRepository: ListsRepository,
  private val settingsRepository: SettingsRepository,
  private val session: MdbListSession,
) {

  suspend fun loadDetails(id: Long) =
    withContext(dispatchers.IO) {
      listsRepository.loadById(id)
    }

  suspend fun updateRanks(
    listId: Long,
    items: List<ListDetailsItem>,
  ): List<ListDetailsItem> =
    withContext(dispatchers.IO) {
      val now = nowUtcMillis()
      val listItems = listsRepository.loadItemsById(listId)
      val updateItems = mutableListOf<ListDetailsItem>()
      val updateItemsDb = mutableListOf<CustomListItem>()
      items.forEachIndexed { index, item ->
        val dbItem = listItems.first { it.id == item.id }.copy(rank = index + 1L, updatedAt = now)
        val updatedItem = item.copy(rank = index + 1L)
        updateItems.add(updatedItem)
        updateItemsDb.add(dbItem)
      }
      val list = listsRepository.loadById(listId)
      if (session.isAuthorized() && settingsRepository.load().mdbListQuickSyncEnabled) {
        list?.idMdbList?.let { id ->
          remoteSource.reorderList(id, updateItemsDb.map { RankedItem(it.type, TmdbId(it.idTmdb)) })
        }
      }
      transactions.withTransaction {
        localSource.customListsItems.update(updateItemsDb)
        localSource.customLists.updateTimestamp(listId, now)
      }
      updateItems
    }

  suspend fun deleteList(
    listId: Long,
    removeFromMdbList: Boolean,
  ) = withContext(dispatchers.IO) {
    val isAuthorized = session.isAuthorized()
    val isQuickRemove = settingsRepository.load().mdbListQuickRemoveEnabled
    val list = listsRepository.loadById(listId)
    val listIdMdbList = list?.idMdbList

    if (isQuickRemove && isAuthorized && removeFromMdbList && listIdMdbList != null) {
      try {
        remoteSource.deleteList(listIdMdbList)
      } catch (error: Throwable) {
        when (ErrorHelper.parse(error)) {
          is ShowlyError.ResourceNotFoundError -> Unit
          else -> throw error
        }
      }
    }

    listsRepository.deleteList(listId)
  }

  suspend fun isQuickRemoveEnabled(list: CustomList) =
    withContext(dispatchers.IO) {
      session.isAuthorized() && list.idMdbList != null && settingsRepository.load().mdbListQuickRemoveEnabled
    }
}
