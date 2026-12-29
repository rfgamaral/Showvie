package com.michaldrabik.ui_base.common.sheets.ratings

import androidx.core.widget.doAfterTextChanged
import com.michaldrabik.ui_base.databinding.ViewRatingCommentBinding
import com.michaldrabik.ui_base.utilities.extensions.hideKeyboard
import com.michaldrabik.ui_base.utilities.extensions.showKeyboard
import com.michaldrabik.ui_base.utilities.extensions.visibleIf

internal class RatingCommentEditor(
  private val binding: ViewRatingCommentBinding,
  private val inline: Boolean,
) {
  private var onChanged: ((String, Boolean) -> Unit)? = null

  init {
    with(binding) {
      ratingCommentInput.minLines = if (inline) 1 else 2
      ratingCommentInput.setOnFocusChangeListener { _, _ -> showDetails() }
      ratingCommentInput.doAfterTextChanged {
        showDetails()
        onChanged?.invoke(it.toString(), ratingCommentSpoiler.isChecked)
      }
      ratingCommentSpoiler.setOnCheckedChangeListener { _, checked ->
        onChanged?.invoke(ratingCommentInput.text.toString(), checked)
      }
    }
  }

  fun bind(
    item: RatingsListItem,
    visible: Boolean,
    enabled: Boolean,
    onEdit: (String, Boolean) -> Unit,
  ) {
    onChanged = null
    with(binding) {
      root.visibleIf(visible)
      if (!visible) return
      ratingCommentInput.isEnabled = enabled
      ratingCommentSpoiler.isEnabled = enabled
      if (ratingCommentInput.text.toString() != item.comment) ratingCommentInput.setText(item.comment)
      ratingCommentSpoiler.isChecked = item.spoiler
      showDetails()
    }
    onChanged = onEdit
  }

  private fun showDetails() {
    with(binding) {
      ratingCommentMeta.visibleIf(!inline || ratingCommentInput.hasFocus() || ratingCommentInput.text.isNotEmpty())
    }
  }

  fun focus() {
    binding.ratingCommentInput.post { binding.ratingCommentInput.showKeyboard() }
  }

  fun hideKeyboard() {
    binding.ratingCommentInput.hideKeyboard()
    binding.ratingCommentInput.clearFocus()
  }
}
