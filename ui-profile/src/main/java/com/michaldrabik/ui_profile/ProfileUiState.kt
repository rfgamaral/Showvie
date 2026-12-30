package com.michaldrabik.ui_profile

import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.michaldrabik.ui_base.mdblist.MdbListStatus

data class ProfileUiState(
  val account: MdbListSession.Account? = null,
  val profile: Profile? = null,
  val fanart: String? = null,
  val status: MdbListStatus? = null,
) {
  val backdrop
    get() = when (profile?.background?.mode) {
      "off" -> null
      "pinned" -> profile.background?.url?.takeIf { it.startsWith("https://") } ?: fanart
      else -> fanart
    }
}
