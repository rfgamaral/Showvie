package com.michaldrabik.ui_base.common.sheets.ratings

data class RatingsListUiState(
  val isLoading: Boolean = false,
  val canComment: Boolean = false,
  val items: List<RatingsListItem> = emptyList(),
) {
  val count get() = items.count { it.rating > 0 }
  val requiresRating get() = items.any { it.hasComment && it.rating == 0F }
  val hasComments get() = items.any { it.hasComment }
}
