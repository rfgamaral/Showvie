package com.michaldrabik.data_local.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "custom_lists",
  indices = [
    Index(value = ["id_mdblist"], unique = true),
  ],
)
data class CustomList(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
  @ColumnInfo(name = "id_mdblist") val idMdbList: Long?,
  @ColumnInfo(name = "id_slug") val idSlug: String,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "description") val description: String?,
  @ColumnInfo(name = "privacy") val privacy: String,
  @ColumnInfo(name = "sort_by_local") val sortByLocal: String,
  @ColumnInfo(name = "sort_how_local") val sortHowLocal: String,
  @ColumnInfo(name = "filter_type_local") val filterTypeLocal: String,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
