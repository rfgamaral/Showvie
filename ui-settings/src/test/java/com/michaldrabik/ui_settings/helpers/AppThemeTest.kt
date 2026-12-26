package com.michaldrabik.ui_settings.helpers

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppThemeTest {

  @Test
  fun `Should find every theme by its saved code`() {
    AppTheme.entries.forEach {
      assertThat(AppTheme.fromCode(it.code)).isEqualTo(it)
    }
  }

  @Test
  fun `Should follow the system if the saved code is unknown`() {
    assertThat(AppTheme.fromCode(99)).isEqualTo(AppTheme.SYSTEM)
  }
}
