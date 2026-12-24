package com.michaldrabik.data_remote.mdblist

import com.michaldrabik.data_remote.di.module.RetrofitModule
import com.michaldrabik.data_remote.mdblist.model.RankedItem
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import java.io.IOException

class MdbListApiTest {

  private var omitEpisodes = false
  private val writes = mutableMapOf<String, String>()
  private val reorders = mutableListOf<String>()
  private val client = OkHttpClient
    .Builder()
    .addInterceptor { chain ->
      val request = chain.request()
      val url = request.url
      val path = url.encodedPath
      request.body?.let {
        val buffer = Buffer()
        it.writeTo(buffer)
        writes[path] = buffer.readUtf8()
      }
      val page = url.queryParameter("cursor")
      val comment = """{"id":19,"user":{"username":"viewer"},"content":"Discussion","spoiler":false,
        "created_at":"2026-03-02T03:04:05Z","like_count":2,"reply_count":1,"is_owner":true}"""
      val reply = comment.replace(""""id":19""", """"id":20,"comment_id":19""")
      val result = when (path) {
        "/discussion/tmdb/show/9" -> {
          check(url.queryParameter("offset") in listOf("0", "1"))
          """{"comments":[$comment],"has_more":true}"""
        }
        "/discussion/tmdb/episode/8" -> if (request.method == "POST") {
          """{"comment":$comment}"""
        } else {
          """{"comments":[$comment],"has_more":false}"""
        }
        "/discussion/comments/19/replies" -> if (request.method == "POST") {
          """{"reply":$reply}"""
        } else {
          """{"replies":[$reply],"has_more":false}"""
        }
        "/discussion/replies/20", "/discussion/comments/19" -> {
          check(request.method == "DELETE")
          """{"deleted":true}"""
        }
        "/mdblist/movie/abc/", "/tmdb/movie/99/" ->
          """{"ids":{"tmdb":99,"mdblist":"abc"},"score":84,"ratings":[{"source":"imdb","value":8.4}]}"""
        "/sync/watched" -> if (page == null) {
          """{"shows":[],"episodes":[],"seasons":[],"movies":[{"tmdb":9}],"pagination":{"next_cursor":"a&b"}}"""
        } else {
          check(page == "a&b")
          if (omitEpisodes) {
            """{"shows":[],"movies":[],"seasons":[]}"""
          } else {
            """{"movies":[],"shows":[],"seasons":[],"episodes":[{"tmdb":8,"show":9,"season":1,"episode":3}]}"""
          }
        }
        "/sync/ratings" ->
          """{"movies":[],"shows":[],"seasons":[],"episodes":[{"rating":9,"rating_precise":8.5,"rated_at":"2026-01-02T03:04:05Z",
            "episode":{"ids":{"tmdb":8},"season":1,"number":3,"show":{"ids":{"tmdb":9}}}}]}"""
        "/sync/onhold" ->
          """{"updated":{"shows":1},"not_found":{"shows":1},
          "errors":[{"ids":{"tmdb":8},"error":"Show not in watch history"}]}"""
        "/sync/dropped/remove" -> """{"removed":{"shows":1}}"""
        "/sync/dropped" -> """{"shows":[{"show":{"ids":{"tmdb":9}},"on_hold":true}]}"""
        "/watchlist/items" -> if (page == null) {
          """{"shows":[],"movies":[{"id":10,"watchlist_at":"2026-03-01T04:05:06Z"}],"next_cursor":"loop"}"""
        } else {
          """{"shows":[],"movies":[],"next_cursor":"loop"}"""
        }
        "/watchlist/items/add" -> """{"not_found":0}"""
        "/lists/user" -> {
          check(url.queryParameter("unified") == null)
          """[{"id":12,"name":"Home","private":true},{"id":16,"name":"Feed","dynamic":true}]"""
        }
        "/lists/user/add" -> """{"id":12,"slug":"home","url":"https://mdblist.com/lists/viewer/home"}"""
        "/lists/12" -> """{"success":true,"id":12,"name":"Tonight","private":true}"""
        "/lists/12/items" -> {
          check(url.queryParameter("unified") == "true" && url.queryParameter("sort") == "usort")
          if (page == null) {
            """[{"id":99,"mediatype":"show","rank":2}]"""
          } else {
            check(page == "abc=")
            """[{"id":99,"mediatype":"movie","rank":1}]"""
          }
        }
        "/lists/12/items/reorder" -> {
          reorders.add(writes.getValue(path))
          """{"success":true}"""
        }
        "/lists/12/items/add" -> """{"not_found":{"shows":[],"movies":[]}}"""
        "/sync/watched/remove" -> """{"not_found":{"episodes":[8]}}"""
        else -> error("Unexpected path $path")
      }
      Response
        .Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .apply { if (path == "/lists/12/items" && page == null) header("X-Next-Cursor", "abc=") }
        .message("test")
        .body(result.toResponseBody())
        .build()
    }.build()
  private val api = MdbListApi(
    Retrofit
      .Builder()
      .client(client)
      .baseUrl("https://api.mdblist.com/")
      .addConverterFactory(RetrofitModule.providesMoshiFactory(RetrofitModule.providesMoshi()))
      .build()
      .create(MdbListService::class.java),
  )

  @Test
  fun `a show without watched episodes stays local without hiding other write errors`() {
    runBlocking {
      assertEquals(setOf(8L), api.changeStatus(listOf(8, 9), true))
      assertTrue(api.changeStatus(listOf(9), null).isEmpty())
      assertTrue(api.changeStatus(listOf(9), false).isEmpty())
      assertTrue(writes.getValue("/sync/dropped").contains("\"on_hold\":false"))
    }
    assertThrows(IOException::class.java) { runBlocking { api.changeStatus(listOf(9), true) } }
  }

  @Test
  fun `discussion posts and replies use the episode ID and distinct deletion routes`() =
    runBlocking {
      val post = api.discussion("episode", 8).single()
      assertTrue(post.is_owner)
      assertEquals(post, api.postComment("episode", 8, "Discussion", false))
      val reply = api.replies(post.id).single()
      assertEquals(post.id, reply.comment_id)
      assertEquals(reply, api.postReply(post.id, 17, "Discussion", false))
      assertTrue(writes.getValue("/discussion/comments/19/replies").contains(""""parent_reply_id":17"""))
      api.deleteComment(reply.id, reply = true)
      api.deleteComment(post.id, reply = false)
    }

  @Test
  fun `media keeps the aggregate distinct from individual source scores`() =
    runBlocking {
      val media = api.media("movie", 99)
      assertEquals(99L, api.resolve("movie", "abc"))
      assertEquals("abc", media.ids.mdblist)
      assertEquals(84F, media.score)
      assertEquals(8.4F, media.ratings.single().value)
    }

  @Test
  fun `watched history follows cursors and keeps episode parents distinct from movies`() =
    runBlocking {
      val result = api.fetchWatched()
      assertEquals(9L, result.movies.single().tmdb)
      assertEquals(9L, result.episodes.single().show)
      assertEquals(8L, result.episodes.single().tmdb)
      val rating = api.fetchRatings().episodes.single()
      assertEquals(8.5F, rating.rating_precise)
      assertEquals(
        9L,
        rating.episode
          ?.show
          ?.ids
          ?.tmdb,
      )
      val hold = api.fetchDroppedShows().single()
      assertEquals(9L, hold.show.tmdbId())
      assertTrue(hold.on_hold)
    }

  @Test
  fun `static list creation and renaming accept only the fields returned by each endpoint`() =
    runBlocking {
      val saved = api.postCreateList("Home")
      assertEquals("home", saved.slug)
      assertTrue(writes.getValue("/lists/user/add").contains(""""private":true"""))
      assertEquals(saved.id, api.fetchSyncLists().single().id)
      assertEquals(saved.id, api.postUpdateList(saved.id, "Tonight").id)
      assertTrue(!writes.getValue("/lists/12").contains("private"))
    }

  @Test
  fun `the unified list order spans pages and takes precedence over stale ranks`() =
    runBlocking {
      val items = api.fetchSyncListItems(12)
      assertEquals(listOf("show", "movie"), items.map { it.mediatype })
      assertEquals(listOf(99L, 99L), items.map { it.tmdbId() })
    }

  @Test
  fun `reordering a long list appends each batch in the requested order`() =
    runBlocking {
      val items = (1L..1001L).map { RankedItem("show", TmdbId(it)) }
      api.reorderList(12, items)
      assertEquals(2, reorders.size)
      assertTrue(reorders.all { it.contains(""""position":"bottom"""") })
      val ids = reorders.flatMap { batch ->
        Regex(""""tmdb":([0-9]+)""").findAll(batch).map { it.groupValues[1].toLong() }
      }
      assertEquals(items.map { it.ids.tmdb }, ids)
    }

  @Test
  fun `list and watchlist endpoints require different TMDB id shapes`() =
    runBlocking {
      api.changeListItems(12, listOf(9), emptyList(), remove = false)
      api.postSyncWatchlist(SyncRequest(shows = listOf(SyncRequest.Change(TmdbId(9)))))
      assertTrue(writes.getValue("/lists/12/items/add").contains(""""shows":[{"tmdb":9}]"""))
      assertTrue(writes.getValue("/watchlist/items/add").contains(""""shows":[{"ids":{"tmdb":9}}]"""))
    }

  @Test
  fun `a partial history cannot erase episodes and a looping discussion stops`() {
    omitEpisodes = true
    assertThrows(IOException::class.java) { runBlocking { api.fetchWatched() } }
    assertThrows(IOException::class.java) { runBlocking { api.discussion("show", 9) } }
  }

  @Test
  fun `a repeated cursor and partial write are failures`() {
    assertThrows(IOException::class.java) { runBlocking { api.fetchWatchlist() } }
    val request = SyncRequest(episodes = listOf(SyncRequest.Change(TmdbId(8))))
    assertThrows(IOException::class.java) { runBlocking { api.postDeleteProgress(request) } }
  }
}
