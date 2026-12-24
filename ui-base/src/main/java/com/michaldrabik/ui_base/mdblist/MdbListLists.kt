package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.CustomList
import com.michaldrabik.data_local.database.model.CustomListItem
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.ListItem
import com.michaldrabik.data_remote.mdblist.model.MdbList
import com.michaldrabik.data_remote.mdblist.model.RankedItem
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.mappers.CustomListMapper
import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.inject.Inject

internal data class ListUpload(
  val id: Long,
  val remoteId: Long?,
  val name: String,
  val renameFrom: Long?,
  val entries: List<CustomListItem>,
  val additions: List<RankedItem>,
)

class MdbListLists @Inject constructor(
  private val local: LocalDataSource,
  private val remote: MdbListApi,
  private val catalog: SyncCatalog,
  private val mapper: CustomListMapper,
  private val transactions: TransactionsProvider,
) {
  private fun nameVersion(name: String): Long {
    val digest = MessageDigest.getInstance("SHA-256").digest(name.toByteArray())
    return ByteBuffer.wrap(digest).long
  }

  private suspend fun confirmedNames() = local.mdbListSyncLog.get("list_names").associate { it.id to it.version }

  suspend fun create(list: CustomList): Long {
    val result = remote.postCreateList(list.name)
    local.customLists.updateMdbListId(list.id, result.id, result.slug.orEmpty(), nowUtcMillis())
    local.mdbListSyncLog.record(listOf(MdbListSyncLog("list_names", result.id, nameVersion(list.name))))
    return result.id
  }

  suspend fun sync() {
    val lists = remote.fetchSyncLists().associateBy { it.id }
    val localLists = local.customLists.getAll()
    val linked = localLists.associateBy { it.idMdbList }
    val names = confirmedNames()
    val synced = mutableMapOf<Long, Long>()
    for (list in lists.values) {
      val existing = linked[list.id]
      val items = remote.fetchSyncListItems(list.id)
      val ranked = items.associateBy { item ->
        val mode = Mode.fromType(requireNotNull(item.mediatype))
        RankedItem(mode.type, TmdbId(item.tmdbId()))
      }
      require(ranked.size == items.size)
      val id = transactions.withTransaction {
        val current = existing?.let { local.customLists.getById(it.id) ?: return@withTransaction null }
        importList(list, current, names[list.id])
      } ?: continue
      val available = importItems(id, list.id, ranked)
      val current = local.customLists.getById(id) ?: continue
      val entries = local.customListsItems.getItemsById(id)
      if (current.name == list.name && entries.map { it.rankedItem() } == available) {
        synced[list.id] = current.updatedAt
      }
    }
    transactions.withTransaction {
      val previous = local.mdbListSyncLog.get("lists").associate { it.id to it.version }
      for (list in localLists) {
        val remoteId = list.idMdbList ?: continue
        if (remoteId in lists) continue
        val current = local.customLists.getById(list.id) ?: continue
        if (previous[remoteId] == current.updatedAt && current.description.isNullOrBlank()) {
          local.customLists.deleteById(list.id)
        } else {
          local.customLists.update(listOf(current.copy(idMdbList = null, idSlug = "")))
        }
        Mode.entries.forEach { local.mdbListSyncLog.replace("list:$remoteId:${it.type}", emptyMap()) }
      }
      local.mdbListSyncLog.replace("lists", synced)
      local.mdbListSyncLog.replace("list_names", lists.mapValues { nameVersion(it.value.name) })
    }
  }

  private suspend fun importList(
    list: MdbList,
    existing: CustomList?,
    previousName: Long?,
  ): Long {
    val data = mapper.toDatabase(mapper.fromNetwork(list))
    if (existing == null) {
      return local.customLists
        .insert(listOf(data))
        .single()
        .also { check(it > 0) }
    }
    local.customLists.update(
      listOf(
        existing.copy(
          name = if (previousName == nameVersion(existing.name)) list.name else existing.name,
          idSlug = data.idSlug,
          privacy = data.privacy,
          description = existing.description ?: data.description,
          updatedAt = maxOf(existing.updatedAt, data.updatedAt),
        ),
      ),
    )
    return existing.id
  }

  private suspend fun importItems(
    id: Long,
    remoteId: Long,
    items: Map<RankedItem, ListItem>,
  ): List<RankedItem> {
    val saved = local.customListsItems.getItemsById(id)
    val missing = items.keys - saved.mapTo(mutableSetOf()) { it.rankedItem() }
    val unavailable = mutableSetOf<RankedItem>()
    for (mode in Mode.entries) {
      val ids = missing.filter { it.mediatype == mode.type }.map { it.ids.tmdb }
      catalog.ensure(mode, ids, skipUnavailable = true).mapTo(unavailable) { RankedItem(mode.type, TmdbId(it)) }
    }
    val available = items.keys - unavailable
    val now = nowUtcMillis()
    transactions.withTransaction {
      val current = local.customListsItems
        .getItemsById(id)
        .associateBy { it.rankedItem() }
        .toMutableMap()
      for (mode in Mode.entries) {
        val key = "list:$remoteId:${mode.type}"
        val ids = available
          .filter { it.mediatype == mode.type }
          .associate { it.ids.tmdb to (current[it]?.createdAt ?: now) }
        for ((_, tmdb, version) in local.mdbListSyncLog.get(key)) {
          val item = RankedItem(mode.type, TmdbId(tmdb))
          if (tmdb in ids || current[item]?.createdAt != version) continue
          local.customListsItems.deleteItem(id, tmdb, mode.type)
          current.remove(item)
        }
        local.mdbListSyncLog.replace(key, ids)
      }
      val updated = mutableListOf<CustomListItem>()
      (available + current.keys).forEachIndexed { index, item ->
        val rank = index + 1L
        val entry = current[item]
        if (entry == null) {
          local.customListsItems.insertItem(
            CustomListItem(
              idList = id,
              idTmdb = item.ids.tmdb,
              type = item.mediatype,
              rank = rank,
              listedAt = items
                .getValue(item)
                .added_at
                .toUtcDateTime()
                ?.toMillis() ?: now,
              createdAt = now,
              updatedAt = now,
            ),
          )
        } else if (entry.rank != rank) {
          updated += entry.copy(rank = rank)
        }
      }
      local.customListsItems.update(updated)
    }
    return available.toList()
  }

  internal suspend fun pending(): List<ListUpload> {
    val names = confirmedNames()
    return local.customLists.getAll().sortedBy { it.id }.mapNotNull { list ->
      val remoteId = list.idMdbList
      val renameFrom = names[remoteId]?.takeUnless { it == nameVersion(list.name) }
      val entries = local.customListsItems.getItemsById(list.id)
      val existing = if (remoteId == null) {
        emptySet()
      } else {
        Mode.entries
          .flatMap { mode ->
            local.mdbListSyncLog.get("list:$remoteId:${mode.type}").map { RankedItem(mode.type, TmdbId(it.id)) }
          }.toSet()
      }
      val additions = entries.map { it.rankedItem() } - existing
      if (remoteId != null && renameFrom == null && additions.isEmpty()) return@mapNotNull null
      ListUpload(list.id, remoteId, list.name, renameFrom, entries, additions)
    }
  }

  internal suspend fun upload(list: ListUpload) {
    val current = requireNotNull(local.customLists.getById(list.id))
    check(current.idMdbList == list.remoteId && current.name == list.name)
    check(local.customListsItems.getItemsById(list.id) == list.entries)
    val id = list.remoteId ?: create(current)
    if (list.renameFrom != null) {
      remote.postUpdateList(id, list.name)
      local.mdbListSyncLog.record(listOf(MdbListSyncLog("list_names", id, nameVersion(list.name))))
    }
    if (list.additions.isEmpty()) return
    val dates = list.entries.associate { it.rankedItem() to it.createdAt }
    list.additions.chunked(200).forEach { batch ->
      remote.changeListItems(
        id,
        shows = batch.filter { it.mediatype == Mode.SHOWS.type }.map { it.ids.tmdb },
        movies = batch.filter { it.mediatype == Mode.MOVIES.type }.map { it.ids.tmdb },
        remove = false,
      )
      val log = batch.map { MdbListSyncLog("list:$id:${it.mediatype}", it.ids.tmdb, dates.getValue(it)) }
      local.mdbListSyncLog.record(log)
    }
    remote.reorderList(id, list.additions)
  }

  private fun CustomListItem.rankedItem() = RankedItem(type, TmdbId(idTmdb))
}
