package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.data_remote.mdblist.model.Activities
import java.util.concurrent.TimeUnit.DAYS
import java.util.concurrent.TimeUnit.MINUTES
import kotlin.math.ceil
import kotlin.math.sqrt

internal object SyncPolicy {
  fun intervalMinutes(limit: Long): Long {
    if (limit < 0) return 15
    if (limit == 0L) return 180
    return ceil(4320 / sqrt(limit.toDouble())).toLong().coerceIn(15, 1440)
  }

  fun shouldCheck(
    now: Long,
    last: Long,
    limit: Long,
    remaining: Long,
    reset: Long,
    retry: Long,
    foreground: Boolean = false,
  ): Boolean {
    if (now / 1000 < retry) return false
    if (now / 1000 < reset && limit > 0 && remaining <= limit / 10) return false
    val interval = if (foreground) 5L else intervalMinutes(limit)
    return last <= 0 || last > now || now - last >= MINUTES.toMillis(interval)
  }

  fun refreshAll(
    now: Long,
    lastFullImport: Long,
  ) = lastFullImport <= 0L || now < lastFullImport || now - lastFullImport >= DAYS.toMillis(1)

  fun versions(activity: Activities) =
    with(activity) {
      mapOf(
        "history" to listOf(watched_at, season_watched_at, episode_watched_at, journal_at).joinToString(),
        "ratings" to listOf(rated_at, journal_at).joinToString(),
        "watchlist" to watchlisted_at.orEmpty(),
        "dropped" to dropped_at.orEmpty(),
        "lists" to list_updated_at.orEmpty(),
      )
    }
}
