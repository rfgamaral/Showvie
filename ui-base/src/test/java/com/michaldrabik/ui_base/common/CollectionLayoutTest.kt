package com.michaldrabik.ui_base.common

import com.michaldrabik.ui_base.common.ListViewMode.GRID_POSTERS
import com.michaldrabik.ui_base.common.ListViewMode.GRID_TITLES
import com.michaldrabik.ui_base.common.ListViewMode.LIST_COMPACT
import com.michaldrabik.ui_base.common.ListViewMode.LIST_NORMAL
import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionLayoutTest {
  private var saved = LIST_NORMAL.name

  @Test
  fun `each tap selects a distinct layout and the fourth returns to the detailed list`() {
    val layout = CollectionLayout(::saved)
    val modes = listOf(LIST_COMPACT, GRID_TITLES, GRID_POSTERS, LIST_NORMAL)

    assertEquals(4, modes.map { it.icon }.distinct().size)
    for (mode in modes) {
      layout.cycle()
      assertEquals(mode, layout.mode.value)
      assertEquals(mode, CollectionLayout(::saved).mode.value)
    }
  }

  @Test
  fun `an unknown saved layout falls back to the detailed list and can still be changed`() {
    saved = "unknown"
    val layout = CollectionLayout(::saved)

    assertEquals(LIST_NORMAL, layout.mode.value)
    layout.cycle()
    assertEquals(LIST_COMPACT.name, saved)
  }
}
