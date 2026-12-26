package com.michaldrabik.data_remote.mdblist.model

import java.io.IOException

data class Activities(
  val watchlisted_at: String?,
  val watched_at: String?,
  val season_watched_at: String?,
  val episode_watched_at: String?,
  val rated_at: String?,
  val dropped_at: String?,
  val list_updated_at: String?,
  val journal_at: String?,
)

data class TmdbId(
  val tmdb: Long,
) {
  init {
    require(tmdb > 0)
  }
}

data class WatchedItem(
  val tmdb: Long,
  val last_watched_at: String?,
  val show: Long?,
)

internal data class RemovePlays(
  val play_ids: List<Long>,
)

internal data class PlayRemoval(
  val removed: List<Long>,
  val not_found: List<Long>,
)

internal data class MovieHistory(
  val truncated: Boolean,
  val plays: List<Play>,
) {
  data class Play(
    val play_id: Long,
    val watched_at: String,
  )
}

internal data class MovieIds(
  val ids: List<Long>,
)

internal data class MovieState(
  val items: List<Item>,
) {
  data class Item(
    val id: Long,
    val watched: Boolean?,
    val last_watched_at: String?,
  )
}

internal data class PlayedTitle(
  val ids: Ids,
) {
  data class Ids(
    val tmdb: Long?,
  )
}

internal data class MoviePlays(
  val movies: List<Play>,
  val pagination: Pagination,
) {
  data class Play(
    val play_id: Long,
    val movie: PlayedTitle,
    val watched_at: String?,
  )
}

internal data class EpisodePlays(
  val episodes: List<Play>,
  val pagination: Pagination,
) {
  data class Play(
    val episode: PlayedTitle,
    val watched_at: String?,
  )
}

data class RatingItem(
  val rating: Float,
  val rating_precise: Float?,
  val rated_at: String,
  val movie: Title? = null,
  val show: Title? = null,
  val season: Title? = null,
  val episode: Title? = null,
) {
  data class Title(
    val ids: TmdbId,
    val number: Int? = null,
    val season: Int? = null,
    val show: Title? = null,
  )
}

data class ListItem(
  val id: Long?,
  val ids: TmdbId?,
  val mediatype: String?,
  val watchlist_at: String? = null,
  val added_at: String? = null,
) {
  fun tmdbId() = ids?.tmdb ?: requireNotNull(id).also { require(it > 0) }
}

data class Dropped(
  val show: ListItem,
  val on_hold: Boolean,
  val dropped_at: String?,
)

data class SavedList(
  val id: Long,
  val slug: String?,
  val success: Boolean?,
) {
  init {
    require(id > 0 && success != false)
  }
}

data class MdbList(
  val id: Long,
  val name: String,
  val slug: String?,
  val private: Boolean?,
  val dynamic: Boolean?,
  val description: String? = null,
  val last_updated_at: String? = null,
)

data class Snapshot<T>(
  val movies: List<T> = emptyList(),
  val shows: List<T> = emptyList(),
  val episodes: List<T> = emptyList(),
  val seasons: List<T> = emptyList(),
)

internal data class SyncPage<T>(
  val shows: List<T>,
  val movies: List<T>?,
  val episodes: List<T>?,
  val seasons: List<T>?,
  val pagination: Pagination?,
  val next_cursor: String?,
) {
  fun continuation() = Pagination(pagination?.next_cursor ?: next_cursor, pagination?.has_more)
}

internal data class Pagination(
  val next_cursor: String?,
  val has_more: Boolean?,
)

data class SyncRequest(
  val movies: List<Change> = emptyList(),
  val shows: List<Change> = emptyList(),
  val episodes: List<Change> = emptyList(),
) {
  data class Change(
    val ids: TmdbId,
    val watched_at: String? = null,
    val rating: Float? = null,
    val rated_at: String? = null,
    val seasons: List<Season>? = null,
    val on_hold: Boolean? = null,
  )

  data class Season(
    val number: Int,
    val rating: Float?,
    val rated_at: String?,
  )
}

data class RankedItem(
  val mediatype: String,
  val ids: TmdbId,
)

internal data class ListOrder(
  val items: List<RankedItem>,
  val position: String = "bottom",
)

internal data class ListDetails(
  val name: String,
  val private: Boolean?,
)

internal data class ListItems(
  val shows: List<TmdbId>,
  val movies: List<TmdbId>,
)

class RejectedItemsException : IOException("MDBList rejected one or more items")

internal data class WriteResult(
  val errors: List<Any>?,
  val warnings: List<Any>?,
  val not_found: Any?,
  val success: Boolean?,
) {
  fun checkSuccess() {
    if (success == false || !errors.isNullOrEmpty() || !warnings.isNullOrEmpty() || hasMissingItems(not_found)) {
      throw RejectedItemsException()
    }
  }

  fun checkStatus(ids: List<Long>): Set<Long> {
    if (errors.isNullOrEmpty()) {
      checkSuccess()
      return emptySet()
    }
    val missing = errors
      .map { item ->
        val error = item as? Map<*, *> ?: throw RejectedItemsException()
        val media = error["ids"] as? Map<*, *>
        val id = (media?.get("tmdb") as? Number)?.toLong()
        if (id == null || id !in ids || error["error"] != "Show not in watch history") {
          throw RejectedItemsException()
        }
        id
      }.toSet()
    val count = ((not_found as? Map<*, *>)?.get("shows") as? Number)?.toInt()
    if (count != missing.size || success == false || !warnings.isNullOrEmpty()) throw RejectedItemsException()
    return missing
  }

  private fun hasMissingItems(value: Any?): Boolean =
    when (value) {
      null -> false
      is Number -> value.toLong() > 0
      is List<*> -> value.isNotEmpty()
      is Map<*, *> -> value.values.any(::hasMissingItems)
      else -> true
    }
}
