package com.michaldrabik.ui_settings.sections.mdblist

import com.michaldrabik.ui_base.mdblist.MdbListStatus
import com.michaldrabik.ui_base.mdblist.UploadReview
import com.michaldrabik.ui_model.Settings

data class SettingsMdbListUiState(
  val settings: Settings? = null,
  val isSignedInMdbList: Boolean = false,
  val isSigningOut: Boolean = false,
  val mdbListUsername: String = "",
  val status: MdbListStatus? = null,
  val review: UploadReview? = null,
)
