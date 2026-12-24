package com.michaldrabik.showly2.utilities.deeplink

import com.michaldrabik.common.Mode
import com.michaldrabik.ui_model.IdImdb
import com.michaldrabik.ui_model.IdTmdb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkSourceTest {
  @Test
  fun `season and episode links keep the parent identity and restrict only opaque IDs`() {
    val path = listOf("show", "tt0903747", "season", "1", "episode", "2")
    val link = DeepLinkSource.SeasonSource(DeepLinkSource.ImdbSource(IdImdb("tt0903747")), 1, 2)
    assertEquals(link, DeepLinkSource.parse("mdblist.com", path))
    assertFalse(link.requiresAccount)
    val opaque = listOf("show", "8plj-breaking-bad", "season", "1")
    assertTrue(requireNotNull(DeepLinkSource.parse("mdblist.com", opaque)).requiresAccount)
    assertNull(DeepLinkSource.parse("mdblist.com", opaque + listOf("episode", "-1")))
    assertNull(DeepLinkSource.parse("mdblist.com", path.dropLast(1)))
  }

  @Test
  fun `Movie links use the host to distinguish TMDB numbers from MDBList slugs`() {
    val path = listOf("movie", "550-fight-club")
    assertEquals(DeepLinkSource.TmdbSource(IdTmdb(550), Mode.MOVIES), DeepLinkSource.parse("www.themoviedb.org", path))
    assertEquals(DeepLinkSource.MdbListSource("550", Mode.MOVIES), DeepLinkSource.parse("mdblist.com", path))
    assertNull(DeepLinkSource.parse("mdblist.com.example.org", path))
  }

  @Test
  fun `Show links accept a title suffix and reject malformed paths`() {
    assertEquals(
      DeepLinkSource.MdbListSource("8plj", Mode.SHOWS),
      DeepLinkSource.parse("mdblist.com", listOf("show", "8plj-breaking-bad")),
    )
    assertNull(DeepLinkSource.parse("mdblist.com", listOf("show", "../invalid")))
    assertNull(DeepLinkSource.parse("themoviedb.org", listOf("tv", "9".repeat(25))))
  }
}
