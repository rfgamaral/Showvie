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
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewAvatarBinding
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.visibleIf

class AvatarView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewAvatarBinding.inflate(LayoutInflater.from(context), this)

  init {
    setBackgroundResource(R.drawable.bg_avatar)
  }

  fun bind(account: MdbListSession.Account?) {
    val size = layoutParams.height
    val color = if (account == null) R.attr.colorCardBackground else R.attr.colorAccent
    backgroundTintList = ColorStateList.valueOf(context.colorFromAttr(color))
    with(binding) {
      avatarIcon.setPadding(size / 5)
      avatarIcon.visibleIf(account == null)
      avatarLetter.setTextSize(COMPLEX_UNIT_PX, size * 0.45F)
      avatarLetter.text = account?.name?.let { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }
      Glide
        .with(this@AvatarView)
        .load(account?.avatarUrl)
        .transform(CircleCrop())
        .transition(withCrossFade(200))
        .into(avatarImage)
    }
  }
}
