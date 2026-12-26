package com.michaldrabik.ui_base.common.sheets.ratings

data class RatingsListUiState(
  val isLoading: Boolean = false,
  val items: List<RatingsListItem> = emptyList(),
)
