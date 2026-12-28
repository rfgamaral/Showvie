package com.michaldrabik.ui_my_shows.myshows.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.GridLayout
import androidx.core.view.children
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_my_shows.R
import com.michaldrabik.ui_my_shows.databinding.ViewMyShowsRecentsBinding
import com.michaldrabik.ui_my_shows.myshows.recycler.MyShowsItem

class MyShowsRecentsView : FrameLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewMyShowsRecentsBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    clipChildren = false
  }

  private val itemHeight by lazy { context.dimenToPx(R.dimen.myShowsFanartHeight) }
  private val itemMargin by lazy { context.dimenToPx(R.dimen.spaceTiny) }

  fun bind(
    item: MyShowsItem.RecentsSection,
    itemClickListener: ((MyShowsItem) -> Unit)?,
    itemLongClickListener: ((MyShowsItem) -> Unit)?,
  ) {
    binding.myShowsRecentsContainer.removeAllViews()

    val clickListener: (MyShowsItem) -> Unit = { itemClickListener?.invoke(it) }
    val longClickListener: (MyShowsItem, View) -> Unit = { i, _ -> itemLongClickListener?.invoke(i) }

    item.items.forEachIndexed { index, showItem ->
      val view = MyShowFanartView(context).apply {
        layoutParams = LayoutParams(0, MATCH_PARENT)
        bind(showItem, clickListener, longClickListener)
      }
      val layoutParams = GridLayout.LayoutParams().apply {
        height = itemHeight
        columnSpec = GridLayout.spec(index % 2, 1F)
        if (index % 2 == 0) {
          setMargins(0, itemMargin, itemMargin, itemMargin)
        } else {
          setMargins(itemMargin, itemMargin, 0, itemMargin)
        }
      }
      binding.myShowsRecentsContainer.addView(view, layoutParams)
    }
  }

  override fun onMeasure(
    widthMeasureSpec: Int,
    heightMeasureSpec: Int,
  ) {
    val itemWidth = MeasureSpec.getSize(widthMeasureSpec) / 2 - itemMargin
    binding.myShowsRecentsContainer.children.forEach { it.layoutParams.width = itemWidth }
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
  }
}
