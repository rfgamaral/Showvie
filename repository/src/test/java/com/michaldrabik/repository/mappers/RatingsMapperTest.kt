package com.michaldrabik.repository.mappers

import com.michaldrabik.data_remote.mdblist.model.Media
import org.junit.Assert.assertEquals
import org.junit.Test

class RatingsMapperTest {

  @Test
  fun `only the MDBList and Rotten Tomatoes scores are percentages`() {
    val sources = listOf(
      Media.Source("imdb", 9.5F),
      Media.Source("metacritic", 87F),
      Media.Source("tomatoes", 96F),
    )
    val ratings = RatingsMapper().fromNetwork(Media(Media.Ids(1396, null), 92F, sources))
    assertEquals("92%", ratings.score?.value)
    assertEquals("9.5", ratings.imdb?.value)
    assertEquals("87", ratings.metascore?.value)
    assertEquals("96%", ratings.rottenTomatoes?.value)
  }
}
