package com.michaldrabik.repository.mappers

import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.common.extensions.toUtcDateTime
import com.michaldrabik.data_remote.mdblist.model.MdbList
import com.michaldrabik.ui_model.CustomList
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import com.michaldrabik.data_local.database.model.CustomList as CustomListDb

class CustomListMapper @Inject constructor() {

  fun fromNetwork(list: MdbList) =
    CustomList.create().copy(
      idMdbList = list.id,
      idSlug = list.slug.orEmpty(),
      name = list.name,
      description = list.description,
      updatedAt = list.last_updated_at.toUtcDateTime() ?: nowUtc(),
      privacy = if (list.private == false) "public" else "private",
    )

  fun fromDatabase(list: CustomListDb) =
    CustomList(
      id = list.id,
      idMdbList = list.idMdbList,
      idSlug = list.idSlug,
      name = list.name,
      description = list.description,
      privacy = list.privacy,
      sortByLocal = SortOrder.fromSlug(list.sortByLocal) ?: SortOrder.RANK,
      sortHowLocal = SortType.fromSlug(list.sortHowLocal),
      filterTypeLocal = when {
        list.filterTypeLocal.isEmpty() -> emptyList()
        else -> list.filterTypeLocal.split(",").map { Mode.fromType(it) }
      },
      createdAt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(list.createdAt), ZoneId.of("UTC")),
      updatedAt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(list.updatedAt), ZoneId.of("UTC")),
    )

  fun toDatabase(list: CustomList) =
    CustomListDb(
      id = list.id,
      idMdbList = list.idMdbList,
      idSlug = list.idSlug,
      name = list.name,
      description = list.description,
      privacy = list.privacy,
      sortByLocal = list.sortByLocal.slug,
      sortHowLocal = list.sortHowLocal.slug,
      filterTypeLocal = list.filterTypeLocal.joinToString(",") { it.type },
      createdAt = list.createdAt.toMillis(),
      updatedAt = list.updatedAt.toMillis(),
    )
}
