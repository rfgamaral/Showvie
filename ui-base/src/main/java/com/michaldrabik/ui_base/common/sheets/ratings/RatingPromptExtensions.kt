package com.michaldrabik.ui_base.common.sheets.ratings

import android.content.Context
import android.graphics.drawable.InsetDrawable
import android.widget.ImageView
import androidx.appcompat.content.res.AppCompatResources
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType

fun RatingPrompt.actionText(context: Context): String =
  when (type) {
    RatingType.MOVIE -> context.getString(R.string.textRateMovie)
    RatingType.SHOW -> context.getString(R.string.textRateShow)
    else -> context.getString(R.string.textRateItem, numberText(context))
  }

fun RatingPrompt.subtitle(context: Context): String =
  when (type) {
    RatingType.MOVIE -> context.getString(R.string.textRatingMovie)
    RatingType.SHOW -> context.getString(R.string.textRatingShow)
    RatingType.SEASON -> numberText(context)
    RatingType.EPISODE -> listOfNotNull(numberText(context), episodeTitle?.ifBlank { null }).joinToString(" · ")
  }

private fun RatingPrompt.numberText(context: Context) =
  if (type == RatingType.SEASON) {
    context.getString(R.string.textSeason, seasonNumber)
  } else {
    context.getString(R.string.textSeasonEpisode, seasonNumber, episodeNumber)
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
      else -> R.drawable.ic_star_empty
    },
  )
}

fun ImageView.loadPoster(prompt: RatingPrompt) {
  val iconId = if (prompt.type == RatingType.MOVIE) R.drawable.ic_film else R.drawable.ic_television
  val icon = AppCompatResources.getDrawable(context, iconId)!!.mutate()
  icon.setTint(context.colorFromAttr(R.attr.colorPlaceholderIcon))
  Glide
    .with(this)
    .load(prompt.posterUrl)
    .transform(CenterCrop(), RoundedCorners(context.dimenToPx(R.dimen.mediaTileCorner)))
    .error(InsetDrawable(icon, context.dimenToPx(R.dimen.spaceSmall)))
    .into(this)
}
