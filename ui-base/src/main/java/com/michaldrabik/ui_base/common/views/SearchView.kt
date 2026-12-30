package com.michaldrabik.ui_base.common.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import com.michaldrabik.ui_base.databinding.ViewSearchBinding

class SearchView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  val binding = ViewSearchBinding.inflate(LayoutInflater.from(context), this, true)

  override fun setEnabled(enabled: Boolean) {
    binding.searchViewInput.isEnabled = enabled
    super.setEnabled(enabled)
  }
}
