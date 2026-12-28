package com.michaldrabik.ui_settings.helpers

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppLanguageTest {

  @Test
  fun `every language can be restored from its saved code`() {
    AppLanguage.entries.forEach {
      assertThat(AppLanguage.fromCode(it.code)).isEqualTo(it)
    }
  }

  @Test
  fun `Portuguese without a country keeps Brazilian Portuguese`() {
    assertThat(AppLanguage.fromCode("pt")).isEqualTo(AppLanguage.PORTUGUESE_BRAZIL)
    assertThat(AppLanguage.fromCode("pt-PT")).isEqualTo(AppLanguage.PORTUGUESE_PORTUGAL)
  }
}
