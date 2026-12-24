package com.michaldrabik.ui_backup.features.import_.runners

import com.michaldrabik.common.Mode
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.CustomListItem
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.mappers.CustomListMapper
import com.michaldrabik.ui_backup.features.import_.model.BackupImportStatus.Importing
import com.michaldrabik.ui_backup.model.BackupList
import com.michaldrabik.ui_backup.model.BackupLists
import com.michaldrabik.ui_model.CustomList
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class BackupImportListsRunner @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val local: LocalDataSource,
  private val catalog: SyncCatalog,
  private val transactions: TransactionsProvider,
  private val mapper: CustomListMapper,
) : BackupImportRunner<BackupLists>() {

  override suspend fun run(backup: BackupLists) =
    withContext(dispatchers.IO) {
      for (list in backup.lists) {
        statusListener?.invoke(Importing(list.name))
        for (mode in Mode.entries) {
          catalog.ensure(mode, list.items.filter { it.type == mode.type }.map { it.tmdbId })
        }
        transactions.withTransaction { importList(list) }
      }
    }

  private suspend fun importList(list: BackupList) {
    val createdAt = list.createdAt.toUtcDateTime() ?: nowUtc()
    val existing = local.customLists.getAll().firstOrNull {
      if (list.mdbListId != null) {
        it.idMdbList == list.mdbListId
      } else {
        it.createdAt == createdAt.toMillis() && it.name == list.name
      }
    }
    val id = existing?.id ?: run {
      val restored = CustomList.create().copy(
        idMdbList = list.mdbListId,
        idSlug = list.slugId,
        name = list.name,
        description = list.description,
        privacy = list.privacy,
        createdAt = createdAt,
        updatedAt = list.updatedAt.toUtcDateTime() ?: nowUtc(),
      )
      local.customLists
        .insert(listOf(mapper.toDatabase(restored)))
        .single()
        .also { check(it > 0) }
    }
    for (item in list.items.sortedBy { it.rank }) {
      local.customListsItems.insertItem(
        CustomListItem(
          idList = id,
          idTmdb = item.tmdbId,
          type = item.type,
          rank = if (existing == null) item.rank else 0,
          listedAt = item.listedAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis(),
          createdAt = item.createdAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis(),
          updatedAt = item.updatedAt.toUtcDateTime()?.toMillis() ?: nowUtcMillis(),
        ),
      )
    }
  }
}
