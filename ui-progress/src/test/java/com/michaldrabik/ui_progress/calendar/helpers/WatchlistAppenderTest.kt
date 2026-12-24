package com.michaldrabik.ui_progress.calendar.helpers

import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.data_local.database.model.Season
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Show
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchlistAppenderTest {

  @Test
  fun `a watchlist premiere works on an empty calendar and never duplicates a TMDB episode`() {
    val appender = WatchlistAppender()
    val show = Show.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(81)), firstAired = "2027-01-03T00:00Z")
    val seasons = mutableListOf<Season>()
    val episodes = mutableListOf<Episode>()

    appender.appendWatchlistShows(listOf(show), seasons, episodes)
    assertEquals(81L, seasons.single().idShowTmdb)
    assertEquals(-81L, episodes.single().idTmdb)
    assertEquals(
      "2027-01-03",
      episodes
        .single()
        .firstAired
        ?.toLocalDate()
        .toString(),
    )

    seasons[0] = seasons.single().copy(idTmdb = 200)
    episodes[0] = episodes.single().copy(idTmdb = 81, idSeason = 200)
    appender.appendWatchlistShows(listOf(show), seasons, episodes)
    assertEquals(200L, seasons.single().idTmdb)
    assertEquals(81L, episodes.single().idTmdb)
  }
}
