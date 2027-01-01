package com.michaldrabik.showly2.ui.whatsnew

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.showly2.ui.whatsnew.Changelog.Release
import org.junit.Test
import java.time.LocalDate

class ChangelogTest {

  @Test
  fun `Should read released versions in order and skip unreleased changes`() {
    val changelog =
      """
      # Changelog

      ## Unreleased

      ### New

      - Not out yet.

      ## 2.10.3 - 2027-02-03

      An intro.

      ### Fixed

      - A fix.

      ## 1.0.0 - 2026-12-30
      """.trimIndent()

    val expected = listOf(
      Release(21003, "2.10.3", LocalDate.of(2027, 2, 3), listOf("An intro.", "### Fixed", "- A fix.")),
      Release(10000, "1.0.0", LocalDate.of(2026, 12, 30), emptyList()),
    )

    assertThat(Changelog.parse(changelog)).isEqualTo(expected)
    assertThat(Changelog.parse(changelog.replace("\n", "\r\n"))).isEqualTo(expected)
  }

  @Test
  fun `Should read only unreleased changes`() {
    val release = "## 1.0.0 - 2026-12-30\n\n- Released.\n"
    val changelog = "# Changelog\n\n## Unreleased\n\n### New\n\n- Not out yet.\n\n$release"

    assertThat(Changelog.parseUnreleased(changelog)).containsExactly("### New", "- Not out yet.").inOrder()
    assertThat(Changelog.parseUnreleased("# Changelog\n\n$release")).isEmpty()
  }
}
