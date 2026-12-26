package com.michaldrabik.ui_base.mdblist

import com.michaldrabik.common.Mode
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.CustomListItem
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.Movie
import com.michaldrabik.data_local.utilities.TransactionsProvider
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.model.Dropped
import com.michaldrabik.data_remote.mdblist.model.ListItem
import com.michaldrabik.data_remote.mdblist.model.MdbList
import com.michaldrabik.data_remote.mdblist.model.RankedItem
import com.michaldrabik.data_remote.mdblist.model.RatingItem
import com.michaldrabik.data_remote.mdblist.model.SavedList
import com.michaldrabik.data_remote.mdblist.model.Snapshot
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import com.michaldrabik.data_remote.mdblist.model.WatchedItem
import com.michaldrabik.repository.EpisodesManager
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.repository.SyncCatalog
import com.michaldrabik.repository.mappers.CustomListMapper
import com.michaldrabik.repository.mappers.UserRatingsMapper
import com.michaldrabik.repository.movies.MovieDetailsRepository
import com.michaldrabik.repository.movies.MoviesRepository
import com.michaldrabik.repository.movies.MyMoviesRepository.Play
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_model.CustomList
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.time.Instant

class MdbListImportTest {
  private val local = mockk<LocalDataSource>(relaxed = true)
  private val remote = mockk<MdbListApi>()
  private val transactions = mockk<TransactionsProvider>()
  private val prompts = mockk<RatingPromptsRepository>(relaxed = true)
  private val mapper = CustomListMapper()
  private val lists = MdbListLists(local, remote, mockk(relaxed = true), mapper, transactions)

  init {
    coEvery { transactions.withTransaction<Any?>(any()) } coAnswers { firstArg<suspend () -> Any?>().invoke() }
  }

  @Test
  fun `a play still present after removal leaves local history untouched`() {
    val movies = mockk<MoviesRepository>(relaxed = true)
    val history = MdbListHistory(local, remote, mockk(), mockk(), movies, transactions, prompts)
    val id = IdTmdb(42)
    val play = Play(100, 2)
    coEvery { movies.myMovies.load(id) } returns com.michaldrabik.ui_model.Movie.EMPTY
    coEvery { movies.myMovies.watchHistory(any()) } returns listOf(Play(100, 1), play)
    coEvery { remote.removePlay(2) } returns Unit
    coEvery { remote.fetchMovieHistory(42) } returns mapOf(1L to 100L, 2L to 100L)

    assertThrows(IllegalStateException::class.java) {
      runBlocking { history.removeMoviePlay(id, play) }
    }

    coVerify { remote.removePlay(2) }
    coVerify(exactly = 0) { transactions.withTransaction<Any?>(any()) }
  }

  @Test
  fun `a rewatch keeps the first play as the movie's added date`() =
    runBlocking {
      val first = Instant.parse("2023-12-26T19:40:00Z").toEpochMilli()
      val latest = "2026-12-19T23:54:00Z"
      val movies = mockk<MoviesRepository>(relaxed = true)
      val history = MdbListHistory(local, remote, mockk(relaxed = true), mockk(), movies, transactions, prompts)
      coEvery { remote.fetchWatched() } returns Snapshot(movies = listOf(WatchedItem(42, latest, null)))
      coEvery { remote.fetchMoviePlays(setOf(42L)) } returns mapOf(
        42L to mapOf(2L to Instant.parse(latest).toEpochMilli(), 1L to first),
      )

      history.sync(refreshDates = true)

      coVerify { movies.myMovies.insert(IdTmdb(42), match { it.toInstant() == Instant.parse(latest) }, first) }
      coVerify { prompts.holdImported(RatingType.MOVIE, mapOf(42L to first)) }
    }

  @Test
  fun `only first watches found after the first import can lead to a rating reminder`() =
    runBlocking {
      val date = "2026-03-07T04:05:06Z"
      val time = Instant.parse(date).toEpochMilli()
      val catalog = mockk<SyncCatalog>(relaxed = true)
      val episodes = mockk<EpisodesManager>(relaxed = true)
      val history = MdbListHistory(local, remote, catalog, episodes, mockk(relaxed = true), transactions, prompts)
      val rewatched = mockk<Movie>(relaxed = true) {
        every { idTmdb } returns 1
        every { updatedAt } returns 100
      }
      coEvery { catalog.ensureEpisodes(any(), any(), any()) } returns true
      coEvery { episodes.mergeWatchedEpisodes(9, any(), any()) } returns listOf(4)
      coEvery { local.myMovies.getAll() } returns listOf(rewatched)
      coEvery { remote.fetchWatched() } returns Snapshot(
        movies = listOf(WatchedItem(1, date, null), WatchedItem(2, date, null)),
        episodes = listOf(WatchedItem(3, date, 9), WatchedItem(4, date, 9)),
      )
      coEvery { remote.fetchFirstShowWatches(any()) } returns emptyMap()

      history.sync(firstImport = true)
      coVerify(exactly = 0) { prompts.holdImported(any(), any()) }

      history.sync()
      coVerify { prompts.holdImported(RatingType.MOVIE, mapOf(2L to time)) }
      coVerify { prompts.holdImported(RatingType.EPISODE, mapOf(4L to time)) }
    }

  @Test
  fun `unchanged account activity cannot undo a local unwatch or rating removal`() =
    runBlocking {
      val date = "2026-03-07T04:05:06Z"
      val time = Instant.parse(date).toEpochMilli()
      val movies = mockk<MoviesRepository>(relaxed = true)
      val history = MdbListHistory(local, remote, mockk(relaxed = true), mockk(), movies, transactions, prompts)
      val ratings = MdbListRatings(local, remote, UserRatingsMapper(), transactions)
      val savedRatings = local.ratings
      val rating = RatingItem(5F, null, date, movie = RatingItem.Title(TmdbId(42)))
      coEvery { remote.fetchWatched() } returns Snapshot(movies = listOf(WatchedItem(42, date, null)))
      coEvery { remote.fetchRatings() } returns Snapshot(movies = listOf(rating))
      for (key in listOf("watched:movie", "ratings:movie")) {
        coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 42, time))
      }

      history.sync()
      ratings.sync()

      coVerify(exactly = 0) { movies.myMovies.insert(any(), any()) }
      coVerify(exactly = 0) { savedRatings.replaceAll(any(), any()) }
    }

  @Test
  fun `first import keeps a local dropped show when MDBList says on hold`() =
    runBlocking {
      val shows = mockk<ShowsRepository>(relaxed = true)
      val collection = MdbListCollection(
        local,
        remote,
        mockk(relaxed = true),
        mockk(),
        shows,
        mockk(relaxed = true),
        mockk(relaxed = true),
        transactions,
        mockk(),
      )
      coEvery { local.archiveShows.getAllTmdbIds() } returns listOf(42L)
      coEvery { remote.fetchDroppedShows() } returns listOf(Dropped(ListItem(42, null, "show"), true, null))

      collection.status()

      coVerify(exactly = 0) { shows.myShows.insert(any(), any()) }
      coVerify(exactly = 0) { shows.hiddenShows.delete(any()) }
    }

  @Test
  fun `a watchlist removal only deletes the entry confirmed by the last sync`() =
    runBlocking {
      val collection = MdbListCollection(
        local,
        remote,
        mockk(relaxed = true),
        mockk(relaxed = true),
        mockk(relaxed = true),
        mockk(),
        mockk(),
        transactions,
        mockk(),
      )
      val movies = local.watchlistMovies
      val key = "watchlist:movie"
      val entries = (1L..2L).map { id ->
        mockk<Movie> {
          coEvery { idTmdb } returns id
          coEvery { createdAt } returns id * 100
        }
      }
      coEvery { movies.getAll() } returns entries
      coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 1, 100), MdbListSyncLog(key, 2, 100))
      coEvery { remote.fetchWatchlist() } returns Snapshot()

      collection.watchlist()

      coVerify { movies.deleteById(1) }
      coVerify(exactly = 0) { movies.deleteById(2) }
    }

  @Test
  fun `removing a list item remotely keeps a newer local addition with the same ID`() =
    runBlocking {
      val list = mapper.toDatabase(CustomList.create().copy(id = 12, idMdbList = 100, name = "Weekend"))
      val items = local.customListsItems
      val key = "list:100:movie"
      val movie = CustomListItem(1, 12, 42, "movie", 1, 200, 200, 200)
      coEvery { local.customLists.getAll() } returns listOf(list)
      coEvery { local.customLists.getById(12) } returns list
      coEvery { items.getItemsById(12) } returns listOf(movie)
      coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 42, 100))
      coEvery { remote.fetchSyncLists() } returns listOf(MdbList(100, "Weekend", null, true, false))
      coEvery { remote.fetchSyncListItems(100) } returns emptyList()

      lists.sync()

      coVerify(exactly = 0) { items.deleteItem(12, 42, "movie") }
    }

  @Test
  fun `a watchlist import keeps the date supplied by the account`() =
    runBlocking {
      val movies = mockk<MoviesRepository>(relaxed = true)
      val watchlist = movies.watchlistMovies
      val collection = MdbListCollection(
        local,
        remote,
        mockk(relaxed = true),
        movies,
        mockk(relaxed = true),
        mockk(),
        mockk(),
        transactions,
        mockk(),
      )
      val date = "2026-03-07T04:05:06.789Z"
      val item = ListItem(42, TmdbId(42), "movie", watchlist_at = date)
      coEvery { remote.fetchWatchlist() } returns Snapshot(movies = listOf(item))

      collection.watchlist()

      coVerify { watchlist.insert(IdTmdb(42), Instant.parse(date).toEpochMilli()) }
    }

  @Test
  fun `watchlist import includes tracked shows but skips started and hidden shows`() =
    runBlocking {
      val shows = mockk<ShowsRepository>(relaxed = true)
      val watchlist = shows.watchlistShows
      val tracked = shows.myShows
      val collection = MdbListCollection(
        local,
        remote,
        mockk(relaxed = true),
        mockk(relaxed = true),
        shows,
        mockk(),
        mockk(),
        transactions,
        mockk(),
      )
      val items = (1L..3L).map { ListItem(it, TmdbId(it), "show") }
      coEvery { remote.fetchWatchlist() } returns Snapshot(shows = items)
      coEvery { tracked.exists(IdTmdb(1)) } returns true
      coEvery { local.episodes.getWatchedCount(2L) } returns 1
      coEvery { shows.hiddenShows.exists(IdTmdb(3)) } returns true

      collection.watchlist()

      coVerify(exactly = 1) { watchlist.insert(IdTmdb(1), any()) }
      coVerify(exactly = 0) { watchlist.insert(IdTmdb(2), any()) }
      coVerify(exactly = 0) { watchlist.insert(IdTmdb(3), any()) }
      coVerify(exactly = 0) { tracked.delete(any()) }
    }

  @Test
  fun `a local rename survives import and needs approval before changing the account name`() =
    runBlocking {
      val dao = local.customLists
      var list = mapper.toDatabase(CustomList.create().copy(id = 12, idMdbList = 100, name = "Weekend"))
      val account = MdbList(100, "Weekend", null, true, false)
      var names = emptyList<MdbListSyncLog>()
      coEvery { dao.getAll() } answers { listOf(list) }
      coEvery { dao.getById(12) } answers { list }
      coEvery { local.mdbListSyncLog.get("list_names") } answers { names }
      coEvery { local.mdbListSyncLog.replace("list_names", any()) } answers {
        names = secondArg<Map<Long, Long>>().map { MdbListSyncLog("list_names", it.key, it.value) }
      }
      coEvery { remote.fetchSyncLists() } returns listOf(account)
      coEvery { remote.fetchSyncListItems(100) } returns emptyList()
      lists.sync()
      assertTrue(lists.pending().isEmpty())

      list = list.copy(name = "Tonight")
      coEvery { remote.fetchSyncLists() } returns listOf(account.copy(name = "Tomorrow"))
      lists.sync()
      coVerify { dao.update(match { it.single().name == "Tonight" }) }
      coVerify(exactly = 0) { remote.postUpdateList(any(), any()) }
      val review = lists.pending().single()
      assertNotNull(review.renameFrom)
      coEvery { remote.postUpdateList(100, "Tonight") } returns SavedList(100, null, true)
      lists.upload(review)
      coVerify(exactly = 1) { remote.postUpdateList(100, "Tonight") }
      coVerify(exactly = 0) { remote.reorderList(any(), any()) }
    }

  @Test
  fun `a missing TMDB movie does not block the rest of a mixed list or leave a gap in its ranks`() =
    runBlocking {
      val list = mapper.toDatabase(CustomList.create().copy(id = 12, idMdbList = 100, name = "Weekend"))
      val movies = mockk<MovieDetailsRepository>(relaxed = true)
      val catalog = SyncCatalog(local, mockk(), mockk(), mockk(), mockk(relaxed = true), movies)
      val sync = MdbListLists(local, remote, catalog, mapper, transactions)
      val items = local.customListsItems
      coEvery { local.customLists.getAll() } returns listOf(list)
      coEvery { local.customLists.getById(12) } returns list
      coEvery { local.movies.getById(any<Long>()) } returns null
      coEvery { remote.fetchSyncLists() } returns listOf(MdbList(100, "Weekend", null, true, false))
      coEvery { remote.fetchSyncListItems(100) } returns listOf(
        ListItem(155, null, "movie"),
        ListItem(374771, null, "movie"),
        ListItem(603, null, "movie"),
        ListItem(374771, null, "show"),
      )
      coEvery { movies.load(IdTmdb(374771)) } throws HttpException(Response.error<Unit>(404, "".toResponseBody()))

      sync.sync()

      coVerify(exactly = 3) { items.insertItem(any()) }
      coVerify { items.insertItem(match { it.idTmdb == 155L && it.rank == 1L }) }
      coVerify { items.insertItem(match { it.idTmdb == 603L && it.rank == 2L }) }
      coVerify { items.insertItem(match { it.idTmdb == 374771L && it.type == "show" && it.rank == 3L }) }
      coVerify(exactly = 0) { remote.changeListItems(any(), any(), any(), any()) }
    }

  @Test
  fun `a missing movie is retried and only confirmed when TMDB can supply it`() =
    runBlocking {
      val log = local.mdbListSyncLog
      val movies = mockk<MovieDetailsRepository>()
      val catalog = SyncCatalog(local, mockk(), mockk(), mockk(), mockk(), movies)
      val library = mockk<MoviesRepository>(relaxed = true)
      val history = MdbListHistory(local, remote, catalog, mockk(), library, transactions, prompts)
      val date = "2026-03-07T04:05:06Z"
      coEvery { remote.fetchWatched() } returns Snapshot(movies = listOf(WatchedItem(374771, date, null)))
      coEvery { local.movies.getById(374771L) } returns null
      coEvery { movies.load(IdTmdb(374771)) } throws HttpException(Response.error<Unit>(404, "".toResponseBody()))

      history.sync()

      coVerify { log.replace("watched:movie", emptyMap()) }
      coVerify(exactly = 0) { library.myMovies.insert(any(), any()) }
      coEvery { movies.load(IdTmdb(374771)) } returns mockk()
      history.sync()
      coVerify { log.replace("watched:movie", mapOf(374771L to Instant.parse(date).toEpochMilli())) }
      coVerify(exactly = 1) { library.myMovies.insert(IdTmdb(374771), any()) }
    }

  @Test
  fun `a missing title still fails a strict catalog lookup during restore`() {
    val movies = mockk<MovieDetailsRepository>()
    val catalog = SyncCatalog(local, mockk(), mockk(), mockk(), mockk(), movies)
    coEvery { local.movies.getById(374771L) } returns null
    coEvery { movies.load(IdTmdb(374771)) } throws HttpException(Response.error<Unit>(404, "".toResponseBody()))

    assertThrows(HttpException::class.java) {
      runBlocking { catalog.ensure(Mode.MOVIES, listOf(374771L)) }
    }
  }

  @Test
  fun `a TMDB service failure stops import before watch history is reconciled`() {
    val log = local.mdbListSyncLog
    val movies = mockk<MovieDetailsRepository>()
    val catalog = SyncCatalog(local, mockk(), mockk(), mockk(), mockk(), movies)
    val history = MdbListHistory(local, remote, catalog, mockk(), mockk(), transactions, prompts)
    coEvery { remote.fetchWatched() } returns Snapshot(movies = listOf(WatchedItem(155, "2026-03-07T04:05:06Z", null)))
    coEvery { local.movies.getById(155L) } returns null
    coEvery { movies.load(IdTmdb(155)) } throws HttpException(Response.error<Unit>(503, "".toResponseBody()))

    val failure = assertThrows(HttpException::class.java) { runBlocking { history.sync() } }

    assertEquals(503, failure.code())
    coVerify(exactly = 0) { log.replace(any(), any()) }
  }

  @Test
  fun `an unchanged list costs no writes even when movie and show numbers match`() =
    runBlocking {
      val list = mapper.toDatabase(CustomList.create().copy(id = 12, idMdbList = 100, name = "Weekend"))
      val items = local.customListsItems
      val dao = local.customLists
      val movie = CustomListItem(1, 12, 42, "movie", 1, 0, 0, 0)
      val show = movie.copy(id = 2, type = "show", rank = 2)
      coEvery { dao.getAll() } returns listOf(list)
      coEvery { dao.getById(12) } returns list
      coEvery { items.getItemsById(12) } returns listOf(movie, show)
      coEvery { remote.fetchSyncLists() } returns listOf(MdbList(100, "Weekend", null, true, false))
      coEvery { remote.fetchSyncListItems(100) } returns
        listOf(ListItem(42, null, "movie"), ListItem(42, null, "show"))

      lists.sync()
      for (type in listOf("show", "movie")) {
        val key = "list:100:$type"
        coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 42, 0))
      }
      lists.pending().forEach { lists.upload(it) }

      coVerify(exactly = 1) { remote.fetchSyncListItems(100) }
      coVerify(exactly = 0) { remote.changeListItems(any(), any(), any(), any()) }
      coVerify(exactly = 0) { remote.reorderList(any(), any()) }
    }

  @Test
  fun `local additions keep their order after the imported items and only missing titles are sent`() =
    runBlocking {
      val list = mapper.toDatabase(CustomList.create().copy(id = 12, idMdbList = 100, name = "Weekend"))
      val items = local.customListsItems
      val dao = local.customLists
      val movie = CustomListItem(1, 12, 42, "movie", 1, 0, 0, 0)
      val show = movie.copy(id = 2, type = "show", rank = 2)
      val extra = movie.copy(id = 3, idTmdb = 17, rank = 3)
      val ordered = listOf(show.copy(rank = 1), movie.copy(rank = 2), extra)
      coEvery { dao.getAll() } returns listOf(list)
      coEvery { dao.getById(12) } returns list
      val original = listOf(movie, show, extra)
      coEvery { items.getItemsById(12) } returnsMany listOf(original, original, ordered)
      coEvery { remote.fetchSyncLists() } returns listOf(MdbList(100, "Weekend", null, true, false))
      coEvery { remote.fetchSyncListItems(100) } returns listOf(ListItem(42, null, "show"))
      coEvery { remote.changeListItems(100, emptyList(), listOf(42L, 17L), false) } returns Unit
      coEvery { remote.reorderList(100, any()) } returns Unit

      lists.sync()
      val key = "list:100:show"
      coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 42, 0))
      lists.upload(lists.pending().single())

      coVerify { items.update(ordered.take(2)) }
      coVerify { remote.changeListItems(100, emptyList(), listOf(42L, 17L), false) }
      coVerify { remote.reorderList(100, listOf(movie, extra).map { RankedItem(it.type, TmdbId(it.idTmdb)) }) }
    }

  @Test
  fun `a missing list is removed only if it was synced and still matches the last import`() =
    runBlocking {
      val dao = local.customLists
      val log = local.mdbListSyncLog
      val original = mapper.toDatabase(CustomList.create().copy(id = 12, idMdbList = 100, name = "Weekend"))
      val changed = original.copy(id = 13, idMdbList = 101, updatedAt = original.updatedAt + 1)
      val restored = original.copy(id = 14, idMdbList = 102)
      val described = original.copy(id = 15, idMdbList = 103, description = "Only on this device")
      val all = listOf(original, changed, restored, described)
      coEvery { dao.getAll() } returns all
      all.forEach { coEvery { dao.getById(it.id) } returns it }
      coEvery { remote.fetchSyncLists() } returns emptyList()
      coEvery { log.get("lists") } returns
        listOf(100L, 101L, 103L).map { MdbListSyncLog("lists", it, original.updatedAt) }

      lists.sync()

      coVerify(exactly = 1) { dao.deleteById(any()) }
      coVerify { dao.deleteById(original.id) }
      for (retained in listOf(changed, restored, described)) {
        coVerify { dao.update(listOf(retained.copy(idMdbList = null, idSlug = ""))) }
      }
    }
}
