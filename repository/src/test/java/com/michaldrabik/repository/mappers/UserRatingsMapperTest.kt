package com.michaldrabik.repository.mappers

import com.michaldrabik.data_remote.mdblist.model.RatingItem
import com.michaldrabik.data_remote.mdblist.model.TmdbId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserRatingsMapperTest {
  private val mapper = UserRatingsMapper()
  private val parent = RatingItem.Title(TmdbId(1396))
  private val date = "2026-01-02T03:04:05.321Z"

  @Test
  fun `season ratings preserve half steps and use the show ID when written`() {
    val season = RatingItem.Title(TmdbId(3572), number = 1, show = parent)
    val rating = mapper.fromNetwork(RatingItem(9F, 8.5F, date, season = season), "season")
    assertEquals(3572L, rating.idTmdb)
    assertEquals(1396L, rating.idShowTmdb)
    assertEquals(8.5F, rating.rating)
    val change = mapper.toNetwork(listOf(rating)).shows.single()
    assertEquals(1396L, change.ids.tmdb)
    val value = requireNotNull(change.seasons).single()
    assertEquals(1, value.number)
    assertEquals(date, value.rated_at)
    assertEquals(8.5F, value.rating)
  }

  @Test
  fun `episode ratings keep the parent for backups and use the episode ID on removal`() {
    val episode = RatingItem.Title(TmdbId(62085), number = 3, season = 1, show = parent)
    val rating = mapper.fromNetwork(RatingItem(8F, null, date, episode = episode), "episode")
    assertEquals(1396L, rating.idShowTmdb)
    assertEquals(1, rating.seasonNumber)
    assertEquals(3, rating.episodeNumber)
    assertEquals(8F, rating.rating)
    val change = mapper.toNetwork(listOf(rating), remove = true).episodes.single()
    assertEquals(62085L, change.ids.tmdb)
    assertNull(change.rating)
    assertNull(change.rated_at)
  }
}
