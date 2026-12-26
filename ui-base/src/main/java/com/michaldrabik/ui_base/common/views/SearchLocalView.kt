package com.michaldrabik.ui_base.common.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.widget.doAfterTextChanged
import com.michaldrabik.ui_base.common.behaviour.ScrollableViewBehaviour
import com.michaldrabik.ui_base.databinding.ViewSearchLocalBinding
import com.michaldrabik.ui_base.utilities.extensions.fadeIn
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.hideKeyboard
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.showKeyboard
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.visibleIf

class SearchLocalView :
  FrameLayout,
  CoordinatorLayout.AttachedBehavior {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  val binding = ViewSearchLocalBinding.inflate(LayoutInflater.from(context), this, true)

  var onCloseClickListener: (() -> Unit)? = null

  init {
    binding.searchViewLocalIcon.onClick { onCloseClickListener?.invoke() }
  }

  fun bind(
    isSearching: Boolean,
    onQueryChanged: (String) -> Unit,
  ) {
    visibleIf(isSearching)
    with(binding.searchViewLocalInput) {
      visibleIf(isSearching)
      doAfterTextChanged { onQueryChanged(it.toString()) }
    }
  }

  fun open() {
    fadeIn(150)
    binding.searchViewLocalInput.visible()
    binding.searchViewLocalInput.showKeyboard()
  }

  fun dismissKeyboard() {
    with(binding.searchViewLocalInput) {
      hideKeyboard()
      clearFocus()
    }
  }

  fun close() {
    dismissKeyboard()
    binding.searchViewLocalInput.setText("")
    binding.searchViewLocalInput.gone()
    gone()
  }

  override fun getBehavior() = ScrollableViewBehaviour()

  override fun setEnabled(enabled: Boolean) {
    binding.searchViewLocalInput.isEnabled = enabled
  }
}
