package com.michaldrabik.ui_base.utilities.extensions

import android.content.Context
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_model.Ratings
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleDetailsTest {

  @Test
  fun `missing duration and votes stay absent on upcoming releases`() {
    val context = mockk<Context>()
    assertEquals("2027 (JP)", context.titleDetails("2027", "jp", 0, emptyList()))
    assertEquals("", context.titleDetails("", "", -1, emptyList()))
    assertNull(Ratings.fromTmdb(0F, 0).tmdb)

    every { context.getString(R.string.textMinutesShort) } returns "min"
    assertEquals("2027 | ⏲ 90 min", context.titleDetails("2027", "", 90, emptyList()))
    assertEquals("8.5", Ratings.fromTmdb(8.456F, 55).tmdb?.value)
  }
}
