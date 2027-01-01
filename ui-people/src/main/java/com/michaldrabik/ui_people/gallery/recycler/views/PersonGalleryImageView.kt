package com.michaldrabik.ui_people.gallery.recycler.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.constraintlayout.widget.ConstraintLayout
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.michaldrabik.common.Config
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.reloadOnResize
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.withFailListener
import com.michaldrabik.ui_base.utilities.extensions.withSuccessListener
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_people.R
import com.michaldrabik.ui_people.databinding.ViewPersonGalleryImageBinding

class PersonGalleryImageView : ConstraintLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewPersonGalleryImageBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
    binding.viewPersonGalleryImage.reloadOnResize()
  }

  private val cornerRadius by lazy { context.dimenToPx(R.dimen.mediaTileCorner) }
  var onItemClickListener: (() -> Unit)? = null

  fun bind(image: Image) {
    clear()
    binding.viewPersonGalleryImage.onClick { onItemClickListener?.invoke() }
    loadImage(image)
  }

  private fun loadImage(image: Image) {
    Glide
      .with(this)
      .load(image.fullFileUrl)
      .transform(CenterCrop(), RoundedCorners(cornerRadius))
      .transition(DrawableTransitionOptions.withCrossFade(Config.IMAGE_FADE_DURATION_MS))
      .withSuccessListener { binding.viewPersonGalleryPlaceholder.gone() }
      .withFailListener { binding.viewPersonGalleryPlaceholder.visible() }
      .into(binding.viewPersonGalleryImage)
  }

  private fun clear() {
    binding.viewPersonGalleryPlaceholder.gone()
    Glide.with(this).clear(binding.viewPersonGalleryImage)
  }
}
