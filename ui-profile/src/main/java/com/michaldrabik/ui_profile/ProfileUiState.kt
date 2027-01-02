package com.michaldrabik.ui_profile

import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.michaldrabik.ui_base.mdblist.MdbListStatus

data class ProfileUiState(
  val account: MdbListSession.Account? = null,
  val profile: Profile? = null,
  val status: MdbListStatus? = null,
) {
  val backdrop
    get() = profile
      ?.background
      ?.takeIf { it.mode == "pinned" }
      ?.url
      ?.takeIf { it.startsWith("https://") }
}
