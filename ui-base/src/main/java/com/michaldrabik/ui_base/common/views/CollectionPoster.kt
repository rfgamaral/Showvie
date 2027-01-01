package com.michaldrabik.ui_base.common.views

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.michaldrabik.common.Config
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewCollectionPosterBinding
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.onLongClick
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.extensions.withFailListener
import com.michaldrabik.ui_base.utilities.extensions.withSuccessListener
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageStatus

class CollectionPoster(
  parent: ViewGroup,
) : RecyclerView.ViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.view_collection_poster, parent, false),
  ) {

  private val binding = ViewCollectionPosterBinding.bind(itemView)
  private val corners = RoundedCorners(itemView.context.dimenToPx(R.dimen.mediaTileCorner))

  fun bind(
    title: String,
    showTitle: Boolean,
    image: Image,
    isMovie: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    loadImage: () -> Unit,
    loadTranslation: () -> Unit,
  ) {
    with(binding) {
      root.contentDescription = title
      root.onClick { onClick() }
      if (onLongClick != null) root.onLongClick { onLongClick() }
      posterTitle.visibleIf(showTitle)
      posterTitle.text = title
      posterFallback.text = title
      posterFallback.visibleIf(!showTitle && image.status == ImageStatus.UNAVAILABLE)
      posterPlaceholder.setImageResource(if (isMovie) R.drawable.ic_film else R.drawable.ic_television)
      posterPlaceholder.visibleIf(image.status == ImageStatus.UNAVAILABLE)
      posterProgress.visibleIf(isLoading)
      poster.setBackgroundResource(
        if (image.status == ImageStatus.UNAVAILABLE) {
          R.drawable.bg_media_view_placeholder
        } else {
          R.drawable.bg_media_view_elevation
        },
      )
      Glide.with(poster).clear(poster)
      if (image.status == ImageStatus.AVAILABLE) {
        Glide
          .with(poster)
          .load(image.fullFileUrl)
          .transform(CenterCrop(), corners)
          .transition(DrawableTransitionOptions.withCrossFade(Config.IMAGE_FADE_DURATION_MS))
          .withSuccessListener {
            posterPlaceholder.gone()
            posterFallback.gone()
            loadTranslation()
          }.withFailListener {
            poster.setBackgroundResource(R.drawable.bg_media_view_placeholder)
            posterPlaceholder.visible()
            if (!showTitle) posterFallback.visible()
            loadTranslation()
          }.into(poster)
      } else if (!isLoading && image.status == ImageStatus.UNKNOWN) {
        loadImage()
      } else if (image.status == ImageStatus.UNAVAILABLE) {
        loadTranslation()
      }
    }
  }
}

fun compactCollectionRow(
  image: ImageView,
  placeholder: ImageView,
  header: TextView,
  title: TextView,
) {
  for (view in listOf(image, placeholder)) {
    view.updateLayoutParams {
      width = view.context.dimenToPx(R.dimen.collectionCompactWidth)
      height = view.context.dimenToPx(R.dimen.collectionCompactHeight)
    }
  }
  val padding = image.context.dimenToPx(R.dimen.spaceSmall)
  placeholder.setPadding(padding, padding, padding, padding)
  header.textSize = 11F
  title.textSize = 16F
}
