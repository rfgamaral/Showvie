@file:Suppress("DEPRECATION")

package com.michaldrabik.data_local.database.dao

import androidx.test.runner.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_local.database.dao.helpers.TestData
import com.michaldrabik.data_local.database.model.MyShow
import com.michaldrabik.data_local.database.model.Show
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class MyShowsDaoTest : BaseDaoTest() {

  private val shows = mutableListOf<Show>()

  @Before
  fun setUp() =
    runBlocking {
      shows.add(TestData.createShow().copy(idTmdb = 1))
      shows.add(TestData.createShow().copy(idTmdb = 2))
      shows.add(TestData.createShow().copy(idTmdb = 3))

      database.showsDao().upsert(shows)
    }

  @Test
  fun shouldInsertAndStoreEntities() {
    runBlocking {
      val myShow = MyShow.fromTmdbId(shows[0].idTmdb, 0, 0, 0)

      database.myShowsDao().insert(listOf(myShow))

      val result = database.myShowsDao().getAll()
      assertThat(result).containsExactlyElementsIn(listOf(shows[0]))
    }
  }

  @Test
  fun shouldReturnIdsOnly() {
    runBlocking {
      val myShow1 = MyShow.fromTmdbId(shows[0].idTmdb, 0, 0, 0)
      val myShow2 = MyShow.fromTmdbId(shows[1].idTmdb, 0, 0, 0)

      database.myShowsDao().insert(listOf(myShow1))
      database.myShowsDao().insert(listOf(myShow2))

      val result = database.myShowsDao().getAllTmdbIds()
      assertThat(result).containsExactlyElementsIn(listOf(shows[0].idTmdb, shows[1].idTmdb))
    }
  }

  @Test
  fun shouldReturnHistoryOfWatchedShowsOnly() {
    runBlocking {
      val episode = TestData.createEpisode()
      database.myShowsDao().insert(listOf(MyShow.fromTmdbId(shows[2].idTmdb, 0, 0, 0)))
      database.seasonsDao().upsert(
        listOf(
          TestData.createSeason().copy(idTmdb = 1, idShowTmdb = shows[0].idTmdb),
          TestData.createSeason().copy(idTmdb = 3, idShowTmdb = shows[2].idTmdb),
        ),
      )
      database.episodesDao().upsert(
        listOf(
          episode.copy(
            idTmdb = 1,
            idSeason = 1,
            idShowTmdb = shows[0].idTmdb,
            isWatched = true,
            lastWatchedAt = ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC),
          ),
          episode.copy(idTmdb = 3, idSeason = 3, idShowTmdb = shows[2].idTmdb),
        ),
      )

      val result = database.myShowsDao().getHistory()
      assertThat(result.map { it.idTmdb }).containsExactly(shows[0].idTmdb)
    }
  }

  @Test
  fun shouldReturnById() {
    runBlocking {
      val myShow1 = MyShow.fromTmdbId(shows[0].idTmdb, 0, 0, 0)
      val myShow2 = MyShow.fromTmdbId(shows[1].idTmdb, 0, 0, 0)

      database.myShowsDao().insert(listOf(myShow1))
      database.myShowsDao().insert(listOf(myShow2))

      val result = database.myShowsDao().getById(shows[1].idTmdb)
      assertThat(result).isEqualTo(shows[1])
    }
  }

  @Test
  fun shouldDeleteByIdWithoutDeletingParent() {
    runBlocking {
      val myShow1 = MyShow.fromTmdbId(shows[1].idTmdb, 0, 0, 0)

      val showsSize = shows.size
      database.myShowsDao().insert(listOf(myShow1))
      database.myShowsDao().deleteById(shows[1].idTmdb)
      val result = database.myShowsDao().getById(shows[1].idTmdb)

      assertThat(result).isNull()
      assertThat(shows).hasSize(showsSize)
    }
  }
}
