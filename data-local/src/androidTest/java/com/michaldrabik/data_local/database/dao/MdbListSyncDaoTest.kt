@file:Suppress("DEPRECATION")

package com.michaldrabik.data_local.database.dao

import androidx.test.runner.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.data_local.database.model.MdbListSyncQueue
import com.michaldrabik.data_local.database.model.MdbListSyncQueue.Type
import com.michaldrabik.data_local.database.model.Rating
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class MdbListSyncDaoTest : BaseDaoTest() {

  @Test
  fun acknowledgingAnOldUploadPreservesNewChangesAndOtherLists() {
    runBlocking {
      val queue = database.mdbListSyncQueueDao()
      val first = MdbListSyncQueue(idTmdb = 42, idList = 3, type = Type.LIST_ITEM_SHOW)
      val second = first.copy(idList = 4)
      val movie = first.copy(type = Type.LIST_ITEM_MOVIE)
      queue.insert(listOf(first))
      val sent = queue.getAll()
      queue.insert(listOf(first.copy(remove = true), second, movie))
      queue.delete(sent)

      assertThat(queue.getAll().map { it.copy(id = 0) })
        .containsExactly(first.copy(remove = true), second, movie)
      queue.deleteAllForList(3)
      assertThat(queue.getAll().single().idList).isEqualTo(4L)
    }
  }

  @Test
  fun acknowledgedChangesOnlyReplaceTheMatchingMediaType() {
    runBlocking {
      val log = database.mdbListSyncLogDao()
      val movie = MdbListSyncLog("watched:movie", 42, 100)
      val episode = movie.copy(bucket = "watched:episode")
      log.record(listOf(movie, episode))
      log.record(listOf(episode.copy(version = 200)))
      log.forget(movie.bucket, listOf(42))
      assertThat(log.get(movie.bucket)).isEmpty()
      assertThat(log.get(episode.bucket)).containsExactly(episode.copy(version = 200))
      log.replace(episode.bucket, mapOf(67L to 500L))
      assertThat(log.get(episode.bucket).single().id).isEqualTo(67L)
    }
  }

  @Test
  fun queuedSeasonRemovalKeepsItsParentAfterTheLocalRatingIsGone() {
    runBlocking {
      val queue = database.mdbListSyncQueueDao()
      val date = ZonedDateTime.parse("2026-03-15T10:00:00Z")
      val rating = Rating(42, "season", 8.5F, 2, null, date, date, date, idShowTmdb = 77)
      val item = MdbListSyncQueue(idTmdb = 42, type = Type.RATE_SEASON, rating = rating)
      database.ratingsDao().replace(rating)
      queue.insert(listOf(item))
      val sent = queue.getAll()
      database.ratingsDao().deleteByType(42, "season")
      queue.insert(listOf(item.copy(remove = true, rating = rating.copy(rating = 0F))))
      queue.delete(sent)

      val change = queue.getAll().single()
      assertThat(change.remove).isTrue()
      assertThat(change.rating?.seasonNumber).isEqualTo(2)
      assertThat(change.rating?.idShowTmdb).isEqualTo(77L)
      assertThat(change.rating?.ratedAt?.toInstant()).isEqualTo(date.toInstant())
    }
  }

  @Test
  fun movieAndShowWithTheSameTmdbIdKeepTheirOwnRatings() {
    runBlocking {
      val ratings = database.ratingsDao()
      val date = ZonedDateTime.parse("2026-01-02T03:04:05Z")
      val movie = Rating(42, "movie", 7.5F, null, null, date, date, date)
      ratings.replace(movie)
      ratings.replace(movie.copy(type = "show", rating = 9F))
      assertThat(ratings.getAll()).hasSize(2)
      ratings.deleteByType(42, "show")
      assertThat(ratings.getAll().single().rating).isEqualTo(7.5F)
    }
  }
}
