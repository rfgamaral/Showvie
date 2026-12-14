package com.michaldrabik.data_local.database.migrations

import androidx.room.migration.Migration

const val DATABASE_VERSION = 1
const val DATABASE_NAME = "showvie.db"

class Migrations {

  fun getAll(): List<Migration> = emptyList()
}
