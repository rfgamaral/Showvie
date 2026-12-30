package com.michaldrabik.ui_profile

import com.michaldrabik.ui_base.mdblist.UploadReview
import com.michaldrabik.ui_base.utilities.events.Event

sealed class ProfileUiEvent<T>(
  action: T,
) : Event<T>(action) {
  data class ReviewUpload(
    val review: UploadReview,
  ) : ProfileUiEvent<UploadReview>(review)
}
