package com.michaldrabik.ui_statistics_movies.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import com.google.android.material.card.MaterialCardView
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_statistics_movies.R
import com.michaldrabik.ui_statistics_movies.databinding.ViewStatisticsMoviesCardTotalTimeBinding
import java.util.concurrent.TimeUnit

class StatisticsMoviesTotalTimeSpentView : MaterialCardView {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewStatisticsMoviesCardTotalTimeBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
    setCardBackgroundColor(context.colorFromAttr(R.attr.colorCardBackground))
    cardElevation = context.dimenToPx(R.dimen.elevationSmall).toFloat()
    strokeWidth = 0
  }

  fun bind(timeMinutes: Int) {
    val hours = TimeUnit.MINUTES.toHours(timeMinutes.toLong()).toInt()
    val days = TimeUnit.MINUTES.toDays(timeMinutes.toLong()).toInt()

    with(binding) {
      viewMoviesTotalTimeSpentHoursValue.text =
        resources.getQuantityString(R.plurals.textStatisticsMoviesTotalTimeSpentHours, hours, hours)

      viewMoviesTotalTimeSpentMinutesValue.text =
        resources.getQuantityString(R.plurals.textStatisticsMoviesTotalTimeSpentMinutes, timeMinutes, timeMinutes)

      viewMoviesTotalTimeSpentSubValue.text =
        resources.getQuantityString(R.plurals.textStatisticsMoviesTotalTimeSpentDays, days, days)
    }
  }
}
