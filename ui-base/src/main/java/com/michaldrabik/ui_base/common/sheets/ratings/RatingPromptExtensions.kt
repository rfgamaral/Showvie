package com.michaldrabik.ui_base.common.sheets.ratings

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.widget.ImageView
import androidx.appcompat.content.res.AppCompatResources
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.michaldrabik.common.Config
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType

fun RatingPrompt.subtitle(context: Context): String? =
  when (type) {
    RatingType.MOVIE, RatingType.SHOW -> null
    RatingType.SEASON -> context.getString(R.string.textSeason, seasonNumber)
    RatingType.EPISODE -> listOfNotNull(
      context.getString(R.string.textSeasonEpisode, seasonNumber, episodeNumber),
      episodeTitle?.ifBlank { null },
    ).joinToString(" · ")
  }

fun ImageView.setStar(
  index: Int,
  rating: Float,
) {
  contentDescription = "${index + 1} / 10"
  isSelected = rating > index
  setImageResource(
    when {
      rating >= index + 1 -> R.drawable.ic_star
      rating > index -> R.drawable.ic_star_half
      else -> R.drawable.ic_rating_star
    },
  )
}

fun ImageView.loadPoster(
  prompt: RatingPrompt,
  corner: Int = R.dimen.mediaTileCorner,
) {
  val iconId = if (prompt.type == RatingType.MOVIE) R.drawable.ic_film else R.drawable.ic_television
  val icon = AppCompatResources.getDrawable(context, iconId)!!.mutate()
  icon.setTint(context.colorFromAttr(R.attr.colorPlaceholderIcon))
  val cornerRadius = context.dimenToPx(corner)
  val loading = GradientDrawable().apply {
    setColor(context.getColor(R.color.colorGrayDark))
    this.cornerRadius = cornerRadius.toFloat()
  }
  Glide
    .with(this)
    .load(prompt.posterUrl)
    .transform(CenterCrop(), RoundedCorners(cornerRadius))
    .transition(DrawableTransitionOptions.withCrossFade(Config.IMAGE_FADE_DURATION_MS))
    .placeholder(loading)
    .error(InsetDrawable(icon, context.dimenToPx(R.dimen.spaceSmall)))
    .into(this)
}
