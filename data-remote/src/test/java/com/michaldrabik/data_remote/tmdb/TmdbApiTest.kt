package com.michaldrabik.data_remote.tmdb

import com.michaldrabik.data_remote.di.module.RetrofitModule
import com.michaldrabik.data_remote.tmdb.api.TmdbApi
import com.michaldrabik.data_remote.tmdb.api.TmdbService
import com.michaldrabik.data_remote.tmdb.model.TmdbPerson
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbApiTest {

  private val client = OkHttpClient
    .Builder()
    .addInterceptor { chain ->
      val request = chain.request()
      val url = request.url
      val episode = """{"season_number":1,"episode_number":2,"id":82,"name":"Deux"}"""
      val show = """{"media_type":"tv","id":13,"name":"Test Show"}"""
      val movie = """{"media_type":"movie","id":13,"title":"Test Movie"}"""
      val json = when (url.encodedPath) {
        "/3/search/multi" -> if (url.queryParameter("page") == "1") {
          """{"results":[$show,{"media_type":"person","id":13}],"total_pages":2}"""
        } else {
          """{"results":[$show,$movie],"total_pages":2}"""
        }
        "/3/person/8/combined_credits" -> """{"cast":[$movie,$show,$movie],"crew":[]}"""
        "/3/tv/13" ->
          """
          {
            "id":13, "name":"Test Show",
            "seasons":[{"id":21,"season_number":0},{"id":22,"season_number":1}],
            "last_episode_to_air":$episode,
            "external_ids":{"imdb_id":"tt123"},
            "videos":{"results":[{"site":"YouTube","type":"Trailer","key":"demo"}]}
          }
        """
        "/3/tv/13/season/1/episode/2/external_ids" -> """{"id":82,"imdb_id":"tt456","tvdb_id":13}"""
        "/3/tv/13/season/1" -> """{"id":22,"season_number":1,"episodes":[$episode]}"""
        "/3/tv/13/season/0" -> """{"id":21,"season_number":0,"episodes":[]}"""
        "/3/movie/13" -> """{"id":13,"belongs_to_collection":{"id":7,"name":"Set"}}"""
        "/3/collection/7" -> if (url.queryParameter("language") == "fr") {
          """{"id":7,"name":"La saga","parts":[$movie]}"""
        } else {
          """{"id":7,"name":"Set","parts":[$movie]}"""
        }
        "/3/movie/13/translations" ->
          """
          {"translations":[
            {"iso_639_1":"fr","iso_3166_1":"CA","data":{"title":"Nom"}},
            {"iso_639_1":"fr","iso_3166_1":"FR","data":{"title":"Titre"}}
          ]}
        """
        else -> error("Unexpected path ${url.encodedPath}")
      }
      Response
        .Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("test")
        .body(json.toResponseBody())
        .build()
    }.build()
  private val api = TmdbApi(
    RetrofitModule.providesTmdbRetrofit(client, RetrofitModule.providesMoshi()).create(TmdbService::class.java),
  )

  @Test
  fun `search and credits separate shows from movies with the same id`() =
    runBlocking {
      val search = api.fetchSearch("test", true)
      assertEquals(listOf("tv", "movie"), search.map { it.media_type })
      val credits = api.fetchPersonCredits(8, TmdbPerson.Type.CAST)
      assertEquals(listOf("movie", "tv"), credits.map { it.media_type })
    }

  @Test
  fun `details preserve external ids and season zero without fabricating a next episode`() =
    runBlocking {
      val show = api.fetchShow(13)
      assertEquals(2, show.airedEpisodes())
      assertEquals("tt123", show.external_ids?.imdb_id)
      assertEquals("https://www.youtube.com/watch?v=demo", show.trailer())
      assertNull(api.fetchNextEpisode(13))
      val seasons = api.fetchSeasons(13)
      assertEquals(listOf(22L, 21L), seasons.map { it.id })
      assertEquals(
        82L,
        seasons
          .first()
          .episodes
          ?.single()
          ?.id,
      )
      val episodeIds = api.fetchEpisodeIds(13, 1, 2)
      assertEquals("tt456", episodeIds.imdb_id)
      assertEquals(13L, episodeIds.tvdb_id)
      assertEquals("Deux", api.fetchSeasonTranslations(13, 1, "fr").single().name)
    }

  @Test
  fun `collections and translations use TMDB ids and regional preferences`() =
    runBlocking {
      val collection = requireNotNull(api.fetchMovieCollection(13, "fr"))
      assertEquals("La saga", collection.name)
      assertEquals("Test Movie", api.fetchMovieCollectionItems(collection.id).single().title)
      assertEquals("Titre", api.fetchTranslation("movie", 13, "fr")?.data?.title)
      assertNull(api.fetchTranslation("movie", 13, "es"))
    }
}
