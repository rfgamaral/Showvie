package com.michaldrabik.showly2.ui.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.ViewRatingReminderBinding
import com.michaldrabik.ui_base.common.sheets.ratings.loadPoster
import com.michaldrabik.ui_base.common.sheets.ratings.subtitle
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType

class RatingReminderView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewRatingReminderBinding.inflate(LayoutInflater.from(context), this)

  var onTitleClick: (() -> Unit)? = null
  var onRateClick: (() -> Unit)? = null
  var onDismissClick: (() -> Unit)? = null

  init {
    clipToOutline = true
    with(binding) {
      ratingReminderContent.onClick { onTitleClick?.invoke() }
      ratingReminderRate.onClick { onRateClick?.invoke() }
      ratingReminderDismiss.onClick { onDismissClick?.invoke() }
    }
  }

  fun bind(prompts: List<RatingPrompt>) {
    val titles = prompts.distinctBy { (it.showId ?: it.id) to (it.type == RatingType.MOVIE) }
    with(binding) {
      listOf(ratingReminderPoster1, ratingReminderPoster2, ratingReminderPoster3).forEachIndexed { index, poster ->
        val prompt = titles.getOrNull(index)
        poster.visibleIf(prompt != null)
        prompt?.let { poster.loadPoster(it, R.dimen.galleryImageCorner) }
      }
      val single = prompts.singleOrNull()
      val subtitle = if (single == null) titles.joinToString { it.title } else single.subtitle(context)
      ratingReminderTitle.text = single?.title
        ?: resources.getQuantityString(R.plurals.textRateItems, prompts.size, prompts.size)
      ratingReminderSubtitle.text = subtitle
      ratingReminderSubtitle.visibleIf(subtitle != null)
      ratingReminderRate.contentDescription = single?.let {
        context.getString(R.string.textRateItem, listOfNotNull(it.title, subtitle).joinToString(", "))
      } ?: ratingReminderTitle.text
    }
  }
}
