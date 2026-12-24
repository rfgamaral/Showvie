package com.michaldrabik.ui_model

import android.os.Parcelable
import com.michaldrabik.common.Mode
import com.michaldrabik.common.extensions.nowUtc
import kotlinx.parcelize.Parcelize
import java.time.ZonedDateTime

@Parcelize
data class CustomList(
  val id: Long,
  val idMdbList: Long?,
  val idSlug: String,
  val name: String,
  val description: String?,
  val privacy: String,
  val sortByLocal: SortOrder,
  val sortHowLocal: SortType,
  val filterTypeLocal: List<Mode>,
  val createdAt: ZonedDateTime,
  val updatedAt: ZonedDateTime,
) : Parcelable {

  companion object {
    fun create() =
      CustomList(
        id = 0,
        idMdbList = null,
        idSlug = "",
        name = "",
        description = null,
        privacy = "private",
        sortByLocal = SortOrder.RANK,
        sortHowLocal = SortType.ASCENDING,
        filterTypeLocal = Mode.getAll(),
        createdAt = nowUtc(),
        updatedAt = nowUtc(),
      )
  }
}
