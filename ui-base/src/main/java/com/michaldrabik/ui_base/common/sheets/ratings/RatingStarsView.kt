package com.michaldrabik.ui_base.common.sheets.ratings

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.view.children
import androidx.core.view.updatePadding
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.colorStateListFromAttr
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx

class RatingStarsView : LinearLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  var onRatingSelected: ((Float) -> Unit)? = null

  var selectedRating = 0F
    private set

  init {
    orientation = HORIZONTAL
    val space = context.dimenToPx(R.dimen.ratingStarSpace)
    val tint = context.colorStateListFromAttr(android.R.attr.textColorPrimary)
    for (value in 1..10) {
      val star = AppCompatImageView(context).apply {
        imageTintList = tint
        scaleType = ImageView.ScaleType.FIT_CENTER
        updatePadding(top = space, bottom = space)
        setOnClickListener {
          val score = if (selectedRating == value.toFloat() && value > 1) value - 0.5F else value.toFloat()
          onRatingSelected?.invoke(score)
        }
      }
      addView(star, LayoutParams(0, LayoutParams.MATCH_PARENT, 1F))
    }
    setRating(0F)
  }

  override fun setEnabled(enabled: Boolean) {
    super.setEnabled(enabled)
    children.forEach { it.isEnabled = enabled }
  }

  fun setRating(rating: Float) {
    selectedRating = rating
    children.forEachIndexed { index, view -> (view as ImageView).setStar(index, rating) }
  }
}
