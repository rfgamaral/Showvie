package com.michaldrabik.ui_progress.progress.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.SortType.ASCENDING
import com.michaldrabik.ui_model.SortType.DESCENDING
import com.michaldrabik.ui_progress.R
import com.michaldrabik.ui_progress.databinding.ViewProgressFiltersBinding
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem.Filters.Filter

class ProgressFiltersView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewProgressFiltersBinding.inflate(LayoutInflater.from(context), this)

  var onSortChipClicked: (() -> Unit)? = null
  var onFilterClicked: ((Filter?) -> Unit)? = null

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    binding.progressFiltersSortingChip.onClick { onSortChipClicked?.invoke() }
  }

  fun bind(filters: ProgressListItem.Filters) {
    fun View.bindFilter(filter: Filter) {
      isSelected = filters.active == filter
      onClick(safe = false) { onFilterClicked?.invoke(if (isSelected) null else filter) }
    }

    with(binding) {
      val sortIcon = when (filters.sortType) {
        ASCENDING -> R.drawable.ic_arrow_alt_up
        DESCENDING -> R.drawable.ic_arrow_alt_down
      }
      progressFiltersSortingChip.closeIcon = ContextCompat.getDrawable(context, sortIcon)
      progressFiltersSortingChip.text = context.getText(filters.sortOrder.displayString)
      progressFiltersUpcomingChip.visibleIf(filters.isUpcomingEnabled)
      progressFiltersUpcomingChip.bindFilter(Filter.UPCOMING)
      progressFiltersOnHoldChip.bindFilter(Filter.ON_HOLD)
      progressFiltersDroppedChip.bindFilter(Filter.DROPPED)
      if (filters.active == Filter.DROPPED) {
        progressFiltersScroll.doOnLayout { it.scrollTo(progressFiltersDroppedChip.left, 0) }
      }
    }
  }
}
