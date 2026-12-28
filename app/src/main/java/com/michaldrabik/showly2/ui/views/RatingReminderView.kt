package com.michaldrabik.showly2.ui.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.ViewRatingReminderBinding
import com.michaldrabik.ui_base.common.sheets.ratings.actionText
import com.michaldrabik.ui_base.common.sheets.ratings.loadPoster
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.RatingPrompt

class RatingReminderView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewRatingReminderBinding.inflate(LayoutInflater.from(context), this)

  var onRateClick: (() -> Unit)? = null
  var onDismissClick: (() -> Unit)? = null

  init {
    clipToOutline = true
    with(binding) {
      ratingReminderContent.onClick { onRateClick?.invoke() }
      ratingReminderDismiss.onClick { onDismissClick?.invoke() }
    }
  }

  fun bind(prompts: List<RatingPrompt>) {
    val titles = prompts.distinctBy { it.title to it.posterUrl }
    with(binding) {
      listOf(ratingReminderPoster1, ratingReminderPoster2, ratingReminderPoster3).forEachIndexed { index, poster ->
        val prompt = titles.getOrNull(index)
        poster.visibleIf(prompt != null)
        prompt?.let { poster.loadPoster(it) }
      }
      ratingReminderAction.text = prompts.singleOrNull()?.actionText(context)
        ?: resources.getQuantityString(R.plurals.textRateItems, prompts.size, prompts.size)
      ratingReminderTitle.text = titles.joinToString { it.title }
    }
  }
}
