package com.michaldrabik.data_remote.mdblist

import com.michaldrabik.data_remote.mdblist.model.DiscussionPage
import com.michaldrabik.data_remote.mdblist.model.DiscussionPost
import com.michaldrabik.data_remote.mdblist.model.Dropped
import com.michaldrabik.data_remote.mdblist.model.ListDetails
import com.michaldrabik.data_remote.mdblist.model.ListItem
import com.michaldrabik.data_remote.mdblist.model.ListItems
import com.michaldrabik.data_remote.mdblist.model.ListOrder
import com.michaldrabik.data_remote.mdblist.model.Message
import com.michaldrabik.data_remote.mdblist.model.MovieIds
import com.michaldrabik.data_remote.mdblist.model.Pagination
import com.michaldrabik.data_remote.mdblist.model.RankedItem
import com.michaldrabik.data_remote.mdblist.model.RemovePlays
import com.michaldrabik.data_remote.mdblist.model.Snapshot
import com.michaldrabik.data_remote.mdblist.model.SyncPage
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.data_remote.mdblist.model.WatchedItem
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MdbListApi @Inject internal constructor(
  private val service: MdbListService,
) {

  suspend fun media(
    type: String,
    tmdb: Long,
  ) = service.media("tmdb", type, tmdb.toString())

  suspend fun resolve(
    type: String,
    id: String,
  ) = service
    .media("mdblist", type, id)
    .ids.tmdb
    .also { require(it > 0) }

  suspend fun fetchProfile(username: String) = service.profile(username)

  suspend fun discussion(
    type: String,
    id: Long,
  ) = posts { service.discussion(type, id, it) }

  suspend fun replies(id: Long) = posts { service.replies(id, it) }

  private suspend fun posts(fetch: suspend (Int) -> DiscussionPage): List<DiscussionPost> {
    val result = linkedMapOf<Long, DiscussionPost>()
    var offset = 0
    do {
      val page = fetch(offset)
      val before = result.size
      for (item in page.comments + page.replies) result[item.id] = item
      if (page.has_more && result.size == before) throw IOException("Repeated MDBList discussion page")
      offset += page.comments.size + page.replies.size
    } while (page.has_more)
    return result.values.toList()
  }

  suspend fun postComment(
    type: String,
    id: Long,
    text: String,
    spoiler: Boolean,
  ) = requireNotNull(service.postComment(type, id, Message(text, spoiler)).comment)

  suspend fun postReply(
    id: Long,
    parent: Long?,
    text: String,
    spoiler: Boolean,
  ) = requireNotNull(service.postReply(id, Message(text, spoiler, parent)).reply)

  suspend fun deleteComment(
    id: Long,
    reply: Boolean,
  ) {
    check(service.deletePost(if (reply) "replies" else "comments", id).deleted)
  }

  suspend fun fetchSyncActivity() = service.activities()

  suspend fun fetchWatched() = collectPages(service::watched, includeEpisodes = true)

  suspend fun fetchMoviePlays(ids: Set<Long>): Map<Long, Map<Long, Long>> {
    val plays = mutableMapOf<Long, MutableMap<Long, Long>>()
    if (ids.isEmpty()) return plays
    forEachPage(service::moviePlays) { page ->
      for (play in page.movies) {
        val id = play.movie.ids.tmdb ?: continue
        if (id !in ids) continue
        require(play.play_id > 0)
        val time = Instant.parse(requireNotNull(play.watched_at)).toEpochMilli()
        plays.getOrPut(id) { mutableMapOf() }[play.play_id] = time
      }
      page.pagination
    }
    return plays
  }

  suspend fun fetchFirstShowWatches(episodes: List<WatchedItem>): Map<Long, Long> {
    val shows = episodes.associate { it.tmdb to requireNotNull(it.show) }
    val first = mutableMapOf<Long, Long>()
    forEachPage(service::episodePlays) { page ->
      for (play in page.episodes) {
        val show = shows[play.episode.ids.tmdb] ?: continue
        val time = Instant.parse(requireNotNull(play.watched_at)).toEpochMilli()
        first[show] = minOf(first[show] ?: time, time)
      }
      page.pagination
    }
    return first
  }

  suspend fun removePlay(playId: Long) {
    require(playId > 0)
    val result = service.removePlays(RemovePlays(listOf(playId)))
    check(playId in result.removed || playId in result.not_found)
  }

  suspend fun fetchMovieHistory(id: Long): Map<Long, Long> {
    val state = service.movieState(MovieIds(listOf(id))).items.single()
    check(state.id == id)
    if (!requireNotNull(state.watched)) return emptyMap()
    val history = service.movieHistory(id)
    val plays = if (history.truncated) {
      fetchMoviePlays(setOf(id)).getValue(id)
    } else {
      history.plays.associate {
        require(it.play_id > 0)
        it.play_id to Instant.parse(it.watched_at).toEpochMilli()
      }
    }
    check(plays.values.maxOrNull() == Instant.parse(requireNotNull(state.last_watched_at)).toEpochMilli())
    return plays
  }

  suspend fun fetchRatings() = collectPages(service::ratings, includeEpisodes = true)

  suspend fun fetchWatchlist() = collectPages(service::watchlist, includeEpisodes = false)

  suspend fun fetchDroppedShows(): List<Dropped> {
    val shows = mutableListOf<Dropped>()
    forEachPage(service::dropped) { page ->
      shows += page.shows
      page.continuation()
    }
    return shows
  }

  suspend fun fetchSyncLists() = service.lists().filter { it.dynamic != true }

  suspend fun fetchSyncListItems(listId: Long): List<ListItem> {
    val items = mutableListOf<ListItem>()
    forEachPage({ service.listItems(listId, it) }) { page ->
      items += page
      null
    }
    return items
  }

  suspend fun postCreateList(name: String) = service.createList(ListDetails(name, private = true))

  suspend fun postUpdateList(
    id: Long,
    name: String,
  ) = service.updateList(id, ListDetails(name, private = null))

  suspend fun deleteList(listId: Long) = service.deleteList(listId).checkSuccess()

  suspend fun reorderList(
    id: Long,
    items: List<RankedItem>,
  ) {
    items.chunked(1000).forEach { service.reorder(id, ListOrder(it)).checkSuccess() }
  }

  suspend fun changeListItems(
    listId: Long,
    shows: List<Long>,
    movies: List<Long>,
    remove: Boolean,
  ) {
    val items = ListItems(shows.map(::TmdbId), movies.map(::TmdbId))
    service.changeList(listId, if (remove) "remove" else "add", items).checkSuccess()
  }

  suspend fun postSyncWatched(request: SyncRequest) = service.write("sync/watched", request).checkSuccess()

  suspend fun postDeleteProgress(request: SyncRequest) = service.write("sync/watched/remove", request).checkSuccess()

  suspend fun postSyncWatchlist(request: SyncRequest) = service.write("watchlist/items/add", request).checkSuccess()

  suspend fun postDeleteWatchlist(request: SyncRequest) =
    service.write("watchlist/items/remove", request).checkSuccess()

  suspend fun changeStatus(
    ids: List<Long>,
    onHold: Boolean?,
  ): Set<Long> {
    val endpoint = when (onHold) {
      true -> "sync/onhold"
      false -> "sync/dropped"
      null -> "sync/dropped/remove"
    }
    val request = SyncRequest(shows = ids.map { SyncRequest.Change(TmdbId(it), on_hold = onHold) })
    return service.write(endpoint, request).checkStatus(ids)
  }

  suspend fun postRatings(request: SyncRequest) = service.write("sync/ratings", request).checkSuccess()

  suspend fun deleteRatings(request: SyncRequest) = service.write("sync/ratings/remove", request).checkSuccess()

  private suspend fun <T> collectPages(
    fetch: suspend (String?) -> Response<SyncPage<T>>,
    includeEpisodes: Boolean,
  ): Snapshot<T> {
    val movies = mutableListOf<T>()
    val shows = mutableListOf<T>()
    val episodes = mutableListOf<T>()
    val seasons = mutableListOf<T>()
    forEachPage(fetch) { page ->
      movies += page.movies ?: throw IOException("Missing movies in MDBList page")
      shows += page.shows
      if (includeEpisodes) {
        episodes += page.episodes ?: throw IOException("Missing episodes in MDBList page")
        seasons += page.seasons ?: throw IOException("Missing seasons in MDBList page")
      }
      page.continuation()
    }
    return Snapshot(movies, shows, episodes, seasons)
  }

  private suspend fun <T> forEachPage(
    fetch: suspend (String?) -> Response<T>,
    append: (T) -> Pagination?,
  ) {
    val cursors = mutableSetOf<String>()
    var cursor: String? = null
    do {
      val response = fetch(cursor)
      val page = response.body() ?: throw HttpException(response)
      val info = append(page)
      cursor = (info?.next_cursor ?: response.headers()["X-Next-Cursor"])?.takeIf { it.isNotBlank() }
      if (cursor != null && !cursors.add(cursor)) throw IOException("Repeated MDBList page")
      if (cursor == null && (info?.has_more == true || response.headers()["X-Has-More"].toBoolean())) {
        throw IOException("Incomplete MDBList page")
      }
    } while (cursor != null)
  }
}
