package com.michaldrabik.ui_show.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.colorStateListFromAttr
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_show.R
import com.michaldrabik.ui_show.ShowDetailsUiState.FollowedState
import com.michaldrabik.ui_show.databinding.ViewAddToShowsButtonBinding

class AddToShowsButton : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewAddToShowsButtonBinding.inflate(LayoutInflater.from(context), this)

  var onMyShowsClickListener: (() -> Unit)? = null
  var onWatchlistClickListener: (() -> Unit)? = null
  var onHiddenClickListener: (() -> Unit)? = null

  init {
    with(binding) {
      addToMyShowsButton.onClick { onMyShowsClickListener?.invoke() }
      watchlistButton.onClick { onWatchlistClickListener?.invoke() }
      addedToButton.onClick { onHiddenClickListener?.invoke() }
    }
  }

  fun setState(state: FollowedState) {
    with(binding) {
      addToMyShowsButton.isVisible = !state.isHidden
      watchlistButton.isVisible = !state.isHidden
      addedToButton.isVisible = state.isHidden
      addToMyShowsButton.setText(if (state.isMyShows) R.string.textMyShows else R.string.textAddToMyShows)
      addToMyShowsButton.render(state.isMyShows, R.string.textInMyShows)
      watchlistButton.render(state.isWatchlist, R.string.textInWatchlist)
    }
  }

  private fun MaterialButton.render(
    selected: Boolean,
    description: Int,
  ) {
    val color = if (selected) R.attr.colorAccent else android.R.attr.textColorPrimary
    val tint = context.colorStateListFromAttr(color)
    setTextColor(context.colorFromAttr(color))
    setIconResource(if (selected) R.drawable.ic_check_small else 0)
    iconTint = tint
    strokeColor = tint
    rippleColor = tint
    ViewCompat.setStateDescription(this, if (selected) context.getString(description) else null)
  }

  override fun setEnabled(enabled: Boolean) {
    super.setEnabled(enabled)
    with(binding) {
      addToMyShowsButton.isEnabled = enabled
      watchlistButton.isEnabled = enabled
      addedToButton.isEnabled = enabled
    }
  }
}
