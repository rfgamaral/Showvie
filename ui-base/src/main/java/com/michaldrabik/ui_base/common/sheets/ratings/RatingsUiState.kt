package com.michaldrabik.ui_base.common.sheets.ratings

data class RatingsUiState(
  val isLoading: Boolean = false,
  val item: RatingsListItem? = null,
  val canRemove: Boolean = false,
  val canComment: Boolean = false,
)
