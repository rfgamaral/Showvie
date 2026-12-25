package com.michaldrabik.ui_base.common

import android.content.Context
import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.michaldrabik.common.Config.LISTS_GRID_SPAN
import com.michaldrabik.common.Config.MAIN_GRID_SPAN_TABLET
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.isTablet
import com.michaldrabik.ui_base.utilities.extensions.withSpanSizeLookup

class CollectionLayoutManager(
  context: Context,
  tabletColumns: Int,
  private val isHeader: (Int) -> Boolean = { false },
) : GridLayoutManager(context, 1) {

  private val listColumns = if (context.isTablet()) tabletColumns else 1
  private val gridColumns = if (context.isTablet()) MAIN_GRID_SPAN_TABLET else LISTS_GRID_SPAN
  private val spacing = context.dimenToPx(R.dimen.spaceSmall)

  var mode = ListViewMode.LIST_NORMAL
    set(value) {
      field = value
      spanCount = if (value.isGrid) gridColumns else listColumns
    }

  init {
    spanCount = listColumns
    withSpanSizeLookup { if (isHeader(it)) spanCount else 1 }
  }

  val decoration = object : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(
      outRect: Rect,
      view: View,
      parent: RecyclerView,
      state: RecyclerView.State,
    ) {
      val position = parent.getChildAdapterPosition(view)
      if (position == RecyclerView.NO_POSITION || isHeader(position)) return
      val span = (view.layoutParams as LayoutParams).spanIndex
      val column = if (parent.layoutDirection == View.LAYOUT_DIRECTION_RTL) spanCount - span - 1 else span
      val gap = if (mode == ListViewMode.LIST_NORMAL) spacing * 2 else spacing
      outRect.set(gap * column / spanCount, gap / 2, gap - gap * (column + 1) / spanCount, gap / 2)
    }
  }
}
