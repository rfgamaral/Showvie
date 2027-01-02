package com.michaldrabik.ui_base.common.views

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.util.TypedValue.COMPLEX_UNIT_PX
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.core.view.setPadding
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewAvatarBinding
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.fadeIfDownloaded
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.extensions.withFailListener

class AvatarView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewAvatarBinding.inflate(LayoutInflater.from(context), this)
  private var account: MdbListSession.Account? = null

  init {
    setBackgroundResource(R.drawable.bg_avatar)
    showLetter(false)
  }

  fun bind(account: MdbListSession.Account?) {
    val size = layoutParams.height
    if (account != this.account) showLetter(false)
    this.account = account
    with(binding) {
      avatarIcon.setPadding(size / 5)
      avatarIcon.visibleIf(account == null)
      avatarLetter.setTextSize(COMPLEX_UNIT_PX, size * 0.45F)
      avatarLetter.text = account?.name?.let { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }
      Glide
        .with(this@AvatarView)
        .load(account?.avatarUrl)
        .transform(CircleCrop())
        .transition(fadeIfDownloaded(200))
        .withFailListener { showLetter(this@AvatarView.account != null) }
        .into(avatarImage)
    }
  }

  override fun onDetachedFromWindow() {
    Glide.with(context.applicationContext).clear(binding.avatarImage)
    super.onDetachedFromWindow()
  }

  private fun showLetter(isVisible: Boolean) {
    val color = if (isVisible) R.attr.colorAccent else R.attr.colorCardBackground
    backgroundTintList = ColorStateList.valueOf(context.colorFromAttr(color))
    binding.avatarLetter.visibleIf(isVisible)
  }
}
