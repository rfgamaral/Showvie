package com.michaldrabik.ui_gallery.fanart.recycler.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.constraintlayout.widget.ConstraintLayout
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.michaldrabik.common.Config
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.reloadOnResize
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.withFailListener
import com.michaldrabik.ui_base.utilities.extensions.withSuccessListener
import com.michaldrabik.ui_gallery.R
import com.michaldrabik.ui_gallery.databinding.ViewGalleryFanartImageBinding
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageFamily

class ArtGalleryFanartView : ConstraintLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewGalleryFanartImageBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
    binding.viewGalleryFanarImage.reloadOnResize()
  }

  var onItemClickListener: (() -> Unit)? = null

  fun bind(image: Image) {
    clear()
    onClick { onItemClickListener?.invoke() }
    with(binding) {
      viewGalleryFanartPlaceholder.setImageResource(
        if (image.family == ImageFamily.MOVIE) R.drawable.ic_film else R.drawable.ic_television,
      )
      viewGalleryFanarImageProgress.visible()
    }
    loadImage(image)
  }

  private fun loadImage(image: Image) {
    with(binding) {
      Glide
        .with(this@ArtGalleryFanartView)
        .load(image.fullFileUrl)
        .transition(DrawableTransitionOptions.withCrossFade(Config.IMAGE_FADE_DURATION_MS))
        .withFailListener {
          viewGalleryFanarImageProgress.gone()
          viewGalleryFanartPlaceholder.visible()
        }.withSuccessListener {
          viewGalleryFanarImageProgress.gone()
          viewGalleryFanartPlaceholder.gone()
        }.into(viewGalleryFanarImage)
    }
  }

  private fun clear() {
    binding.viewGalleryFanarImageProgress.gone()
    binding.viewGalleryFanartPlaceholder.gone()
    Glide.with(this)
  }
}
