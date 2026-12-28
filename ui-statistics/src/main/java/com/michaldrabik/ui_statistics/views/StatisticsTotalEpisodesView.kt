package com.michaldrabik.ui_statistics.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import com.google.android.material.card.MaterialCardView
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_statistics.R
import com.michaldrabik.ui_statistics.databinding.ViewStatisticsCardTotalEpisodesBinding

class StatisticsTotalEpisodesView : MaterialCardView {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewStatisticsCardTotalEpisodesBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
    setCardBackgroundColor(context.colorFromAttr(R.attr.colorCardBackground))
    cardElevation = context.dimenToPx(R.dimen.elevationSmall).toFloat()
    strokeWidth = 0
  }

  fun bind(
    episodesCount: Int,
    episodesShowsCount: Int,
  ) {
    with(binding) {
      viewTotalEpisodesValue.text = resources.getQuantityString(
        R.plurals.textStatisticsTotalEpisodesCount,
        episodesCount,
        episodesCount,
      )
      viewTotalEpisodesSubValue.text = resources.getQuantityString(
        R.plurals.textStatisticsTotalEpisodesShowsCount,
        episodesShowsCount,
        episodesShowsCount,
      )
    }
  }
}
