@file:Suppress("DEPRECATION")

package com.michaldrabik.data_local.database.dao

import androidx.test.runner.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_local.database.dao.helpers.TestData
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class EpisodesDaoTest : BaseDaoTest() {

  @Test
  fun lastWatchedIsTheLatestEpisodeWhenTheyShareADate() {
    runBlocking {
      val dao = database.episodesDao()
      val date = ZonedDateTime.parse("2026-03-20T13:00Z")
      val episode = TestData.createEpisode().copy(isWatched = true, lastWatchedAt = date)
      database.seasonsDao().upsert(
        listOf(TestData.createSeason(), TestData.createSeason().copy(idTmdb = 2, seasonNumber = 2)),
      )
      dao.upsert(
        listOf(
          episode.copy(idTmdb = 1, episodeNumber = 9),
          episode.copy(idTmdb = 2, idSeason = 2, seasonNumber = 2, episodeNumber = 1),
          episode.copy(idTmdb = 3, idSeason = 2, seasonNumber = 2, episodeNumber = 2),
        ),
      )

      assertThat(dao.getLastWatched(1)?.idTmdb).isEqualTo(3)
    }
  }

  @Test
  fun nextUnwatchedIsTheNextAiredEpisodeThenASkippedOneThenAnUpcomingOne() =
    runBlocking {
      val dao = database.episodesDao()
      val today = ZonedDateTime.parse("2026-03-20T13:00Z")
      val tomorrow = today.plusDays(1)
      val now = today.toInstant().toEpochMilli()
      val limit = tomorrow.toInstant().toEpochMilli()
      val skipped = TestData.createEpisode().copy(firstAired = today.minusDays(5))
      val watched = skipped.copy(idTmdb = 2, episodeNumber = 2, isWatched = true, lastWatchedAt = today)
      val next = skipped.copy(idTmdb = 3, episodeNumber = 3)
      val upcoming = skipped.copy(idTmdb = 4, episodeNumber = 4, firstAired = tomorrow)
      val special = skipped.copy(idTmdb = 5, seasonNumber = 0)
      database.seasonsDao().upsert(listOf(TestData.createSeason()))
      dao.upsert(listOf(skipped, watched, next, upcoming, special))

      assertThat(dao.getNextUnwatched(1, now, limit, 1, 2)?.idTmdb).isEqualTo(next.idTmdb)
      assertThat(dao.getNextUnwatched(1, now, limit, 0, 0)?.idTmdb).isEqualTo(skipped.idTmdb)

      dao.upsert(listOf(skipped.copy(firstAired = tomorrow)))
      assertThat(dao.getNextUnwatched(1, now, limit, 0, 0)?.idTmdb).isEqualTo(next.idTmdb)

      dao.upsert(listOf(skipped, next.copy(isWatched = true, lastWatchedAt = today)))
      assertThat(dao.getNextUnwatched(1, now, limit, 1, 3)?.idTmdb).isEqualTo(skipped.idTmdb)

      dao.upsert(listOf(skipped.copy(isWatched = true, lastWatchedAt = today)))
      assertThat(dao.getNextUnwatched(1, now, limit, 1, 3)?.idTmdb).isEqualTo(upcoming.idTmdb)
      assertThat(dao.getNextUnwatched(1, now, now, 1, 3)).isNull()
    }

  @Test
  fun latestWatchTimeReflectsBackdatedWatchesAndRemovals() =
    runBlocking {
      val dao = database.episodesDao()
      val now = ZonedDateTime.parse("2026-03-20T13:00Z")
      val recent = TestData.createEpisode().copy(isWatched = true, lastWatchedAt = now)
      val earlier = recent.copy(idTmdb = 2, episodeNumber = 2, lastWatchedAt = now.minusDays(1))
      database.seasonsDao().upsert(listOf(TestData.createSeason()))
      dao.upsert(listOf(recent, earlier, recent.copy(idTmdb = 3, idShowTmdb = 4)))
      assertThat(dao.getLatestWatchTime(1)).isEqualTo(now.toInstant().toEpochMilli())
      dao.upsert(listOf(recent.copy(isWatched = false)))
      assertThat(dao.getLatestWatchTime(1)).isEqualTo(now.minusDays(1).toInstant().toEpochMilli())
      dao.delete(listOf(earlier))
      assertThat(dao.getLatestWatchTime(1)).isNull()
    }

  @Test
  fun shouldStoreEpisodesForSeason() {
    runBlocking {
      val season = TestData.createSeason()
      val episode1 = TestData.createEpisode().copy(idTmdb = 1)
      val episode2 = TestData.createEpisode().copy(idTmdb = 2)

      database.seasonsDao().upsert(listOf(season))
      database.episodesDao().upsert(listOf(episode1, episode2))

      val result = database.episodesDao().getAllForSeason(1)
      assertThat(result).containsExactlyElementsIn(listOf(episode1, episode2))
    }
  }

  @Test
  fun shouldUpdateEpisodeIfAlreadyExists() {
    runBlocking {
      val season = TestData.createSeason()
      val episode1 = TestData.createEpisode().copy(idTmdb = 1)
      val episode2 = TestData.createEpisode().copy(idTmdb = 2)

      database.seasonsDao().upsert(listOf(season))
      database.episodesDao().upsert(listOf(episode1, episode2))

      val result = database.episodesDao().getAllForSeason(1)
      assertThat(result).containsExactlyElementsIn(listOf(episode1, episode2))

      val updated = episode2.copy(title = "Updated")
      database.episodesDao().upsert(listOf(episode1, updated))

      val result2 = database.episodesDao().getAllForSeason(1)
      assertThat(result2).containsExactlyElementsIn(listOf(episode1, updated))
    }
  }

  @Test
  fun shouldStoreEpisodesForShows() {
    runBlocking {
      val show1 = TestData.createShow().copy(idTmdb = 1)
      val show2 = TestData.createShow().copy(idTmdb = 2)

      val season1 = TestData.createSeason().copy(idShowTmdb = show1.idTmdb)
      val season2 = TestData.createSeason().copy(idShowTmdb = show2.idTmdb)

      val episode1 = TestData.createEpisode().copy(
        idTmdb = 1,
        idShowTmdb = show1.idTmdb,
        idSeason = season1.idTmdb,
      )
      val episode2 = TestData.createEpisode().copy(
        idTmdb = 2,
        idShowTmdb = show2.idTmdb,
        idSeason = season2.idTmdb,
      )

      database.showsDao().upsert(listOf(show1, show2))
      database.seasonsDao().upsert(listOf(season1, season2))
      database.episodesDao().upsert(listOf(episode1, episode2))

      val result2 = database.episodesDao().getAllByShowId(2)
      assertThat(result2).containsExactlyElementsIn(listOf(episode2))
    }
  }

  @Test
  fun shouldReturnWatchedIdsForShow() {
    runBlocking {
      val show = TestData.createShow().copy(idTmdb = 1)

      val season1 = TestData.createSeason().copy(idShowTmdb = show.idTmdb)
      val season2 = TestData.createSeason().copy(idShowTmdb = show.idTmdb)

      val episode1 = TestData.createEpisode().copy(
        idTmdb = 1,
        idShowTmdb = show.idTmdb,
        idSeason = season1.idTmdb,
        isWatched = true,
      )
      val episode2 = TestData.createEpisode().copy(
        idTmdb = 2,
        idShowTmdb = show.idTmdb,
        idSeason = season2.idTmdb,
        isWatched = false,
      )

      database.showsDao().upsert(listOf(show))
      database.seasonsDao().upsert(listOf(season1, season2))
      database.episodesDao().upsert(listOf(episode1, episode2))

      val result = database.episodesDao().getAllWatchedIdsForShows(listOf(show.idTmdb))
      assertThat(result).containsExactlyElementsIn(listOf(episode1.idTmdb))
    }
  }

  @Test
  fun shouldDeleteAllUnwatchedForShow() {
    runBlocking {
      val show = TestData.createShow().copy(idTmdb = 1)

      val season1 = TestData.createSeason().copy(idShowTmdb = show.idTmdb)
      val season2 = TestData.createSeason().copy(idShowTmdb = show.idTmdb)

      val episode1 = TestData.createEpisode().copy(
        idTmdb = 1,
        idShowTmdb = show.idTmdb,
        idSeason = season1.idTmdb,
        isWatched = true,
      )
      val episode2 = TestData.createEpisode().copy(
        idTmdb = 2,
        idShowTmdb = show.idTmdb,
        idSeason = season2.idTmdb,
        isWatched = false,
      )

      database.showsDao().upsert(listOf(show))
      database.seasonsDao().upsert(listOf(season1, season2))
      database.episodesDao().upsert(listOf(episode1, episode2))

      val result = database.episodesDao().getAllByShowId(show.idTmdb)
      assertThat(result).containsExactlyElementsIn(listOf(episode1, episode2))

      database.episodesDao().deleteAllUnwatchedForShow(show.idTmdb)

      val result2 = database.episodesDao().getAllByShowId(show.idTmdb)
      assertThat(result2).containsExactlyElementsIn(listOf(episode1))
    }
  }
}
