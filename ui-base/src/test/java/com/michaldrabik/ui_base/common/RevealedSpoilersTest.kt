package com.michaldrabik.ui_base.common

import android.view.View
import android.widget.TextView
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test

class RevealedSpoilersTest {

  private val spoilers = RevealedSpoilers()
  private var shown: CharSequence = ""
  private var tap: View.OnClickListener? = null

  private val view = mockk<TextView>(relaxed = true) {
    every { id } returns 1
    every { setText(any<CharSequence>()) } answers { shown = firstArg() }
    every { setOnClickListener(any()) } answers { tap = firstArg() }
  }

  @Test
  fun `a revealed spoiler stays visible when its view updates`() {
    bind(itemId = 1, title = "Pilot")
    assertEquals("•••••", shown)

    tap!!.onClick(view)
    bind(itemId = 1, title = "Piloto")

    assertEquals("Piloto", shown)
  }

  @Test
  fun `revealing one item leaves the others hidden in a reused view`() {
    bind(itemId = 1, title = "Pilot")
    tap!!.onClick(view)

    bind(itemId = 2, title = "Finale")

    assertEquals("••••••", shown)
  }

  @Test
  fun `a revealed spoiler hides again once Tap to Reveal is off`() {
    bind(itemId = 1, title = "Pilot")
    tap!!.onClick(view)

    bind(itemId = 1, title = "Pilot", isTapToReveal = false)

    assertEquals("•••••", shown)
  }

  @Test
  fun `a visible item ignores the tap left in a reused view`() {
    bind(itemId = 1, title = "Pilot")

    bind(itemId = 2, title = "Finale", isHidden = false)

    assertEquals("Finale", shown)
    verify { view.isClickable = false }
  }

  private fun bind(
    itemId: Long,
    title: String,
    isHidden: Boolean = true,
    isTapToReveal: Boolean = true,
  ) = spoilers.bind(view, itemId, title, isHidden, isTapToReveal)
}
