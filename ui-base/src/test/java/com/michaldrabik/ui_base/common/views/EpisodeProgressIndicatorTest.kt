package com.michaldrabik.ui_base.common.views

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeProgressIndicatorTest {

  @Test
  fun `one episode left keeps a visible track proportional to the show length`() {
    assertEquals(169F, episodeProgressWidth(55, 56, width = 180, thickness = 4, gap = 4))
    assertEquals(165F, episodeProgressWidth(23, 24, width = 180, thickness = 4, gap = 4))
  }

  @Test
  fun `the first and last episodes stay visible even when each gets less than a pixel`() {
    val first = episodeProgressWidth(1, 1000, width = 180, thickness = 4, gap = 4)!!
    val last = episodeProgressWidth(999, 1000, width = 180, thickness = 4, gap = 4)!!
    assertTrue(first >= 4)
    assertTrue(180 - last - 4 >= 4)
  }

  @Test
  fun `empty and complete bars need no adjustment`() {
    assertNull(episodeProgressWidth(0, 56, width = 180, thickness = 4, gap = 4))
    assertNull(episodeProgressWidth(56, 56, width = 180, thickness = 4, gap = 4))
  }
}
