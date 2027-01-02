package com.michaldrabik.ui_lists.details.recycler

import android.annotation.SuppressLint
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.michaldrabik.ui_base.common.ListViewMode
import com.michaldrabik.ui_base.common.ListViewMode.LIST_NORMAL
import com.michaldrabik.ui_base.common.revealedSpoilers
import com.michaldrabik.ui_base.common.views.CollectionPoster
import com.michaldrabik.ui_lists.details.helpers.ListItemDragListener
import com.michaldrabik.ui_lists.details.helpers.ListItemSwipeListener
import com.michaldrabik.ui_lists.details.helpers.ReorderListCallbackAdapter
import com.michaldrabik.ui_lists.details.views.ListDetailsItemView
import com.michaldrabik.ui_lists.details.views.ListDetailsMovieItemView
import com.michaldrabik.ui_lists.details.views.ListDetailsShowItemView
import java.util.Collections

class ListDetailsAdapter(
  val itemClickListener: (ListDetailsItem) -> Unit,
  val missingImageListener: (ListDetailsItem, Boolean) -> Unit,
  val missingTranslationListener: (ListDetailsItem) -> Unit,
  val itemsChangedListener: () -> Unit,
  val itemsClearedListener: (List<ListDetailsItem>) -> Unit,
  val itemsSwipedListener: (ListDetailsItem) -> Unit,
  val itemDragStartListener: ListItemDragListener,
  val itemSwipeStartListener: ListItemSwipeListener,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>(),
  ReorderListCallbackAdapter {

  companion object {
    private const val VIEW_TYPE_POSTER = 4
    private const val VIEW_TYPE_COMPACT = 5
    private const val VIEW_TYPE_COMPACT_MOVIE = 6
    private const val VIEW_TYPE_SHOW = 1
    private const val VIEW_TYPE_MOVIE = 2
  }

  var items = listOf<ListDetailsItem>()

  var listViewMode: ListViewMode = LIST_NORMAL
    set(value) {
      field = value
      notifyItemRangeChanged(0, items.size)
    }

  fun setItems(
    newItems: List<ListDetailsItem>,
    notifyItemsChange: Boolean,
  ) {
    // Using old DiffUtil method here because of drag and drop issues with asyncDiff.
    val diff = DiffUtil.calculateDiff(ListDetailsDiffCallback(items, newItems))
    diff.dispatchUpdatesTo(this)
    items = newItems
    if (notifyItemsChange) {
      itemsChangedListener.invoke()
    }
  }

  override fun getItemViewType(position: Int): Int {
    val item = items[position]
    return when {
      listViewMode.isGrid -> VIEW_TYPE_POSTER
      item.isShow() -> if (listViewMode == ListViewMode.LIST_COMPACT) VIEW_TYPE_COMPACT else VIEW_TYPE_SHOW
      item.isMovie() -> if (listViewMode == ListViewMode.LIST_COMPACT) VIEW_TYPE_COMPACT_MOVIE else VIEW_TYPE_MOVIE
      else -> throw IllegalStateException()
    }
  }

  override fun onCreateViewHolder(
    parent: ViewGroup,
    viewType: Int,
  ) = when (viewType) {
    VIEW_TYPE_POSTER -> CollectionPoster(parent)
    VIEW_TYPE_SHOW, VIEW_TYPE_COMPACT -> {
      val view = ListDetailsShowItemView(parent.context).apply {
        revealedSpoilers = parent.revealedSpoilers()
        if (viewType == VIEW_TYPE_COMPACT) useCompactLayout()
        itemClickListener = { item -> this@ListDetailsAdapter.itemClickListener(item) }
        missingImageListener = { item, force -> this@ListDetailsAdapter.missingImageListener(item, force) }
        missingTranslationListener = { item -> this@ListDetailsAdapter.missingTranslationListener(item) }
      }
      ListDetailsItemViewHolder(
        view,
        itemDragStartListener,
        itemSwipeStartListener,
      )
    }
    VIEW_TYPE_MOVIE, VIEW_TYPE_COMPACT_MOVIE -> {
      val view = ListDetailsMovieItemView(parent.context).apply {
        revealedSpoilers = parent.revealedSpoilers()
        if (viewType == VIEW_TYPE_COMPACT_MOVIE) useCompactLayout()
        itemClickListener = { item -> this@ListDetailsAdapter.itemClickListener(item) }
        missingImageListener = { item, force -> this@ListDetailsAdapter.missingImageListener(item, force) }
        missingTranslationListener = { item -> this@ListDetailsAdapter.missingTranslationListener(item) }
      }
      ListDetailsItemViewHolder(
        view,
        itemDragStartListener,
        itemSwipeStartListener,
      )
    }
    else -> {
      throw IllegalStateException()
    }
  }

  override fun onBindViewHolder(
    holder: RecyclerView.ViewHolder,
    position: Int,
  ) {
    val item = items[position]
    when (holder.itemViewType) {
      VIEW_TYPE_POSTER -> (holder as CollectionPoster).bind(
        title = item.translation?.title?.takeIf { it.isNotBlank() } ?: item.show?.title ?: item.requireMovie().title,
        showTitle = listViewMode == ListViewMode.GRID_TITLES,
        image = item.image,
        isMovie = item.isMovie(),
        isLoading = item.isLoading,
        onClick = { itemClickListener(item) },
        onLongClick = null,
        loadImage = { missingImageListener(item, true) },
        loadTranslation = { if (item.translation == null) missingTranslationListener(item) },
      )
      VIEW_TYPE_SHOW, VIEW_TYPE_COMPACT -> (holder.itemView as ListDetailsShowItemView).bind(item)
      VIEW_TYPE_MOVIE, VIEW_TYPE_COMPACT_MOVIE -> (holder.itemView as ListDetailsMovieItemView).bind(item)
      else -> throw IllegalStateException()
    }
  }

  override fun getItemCount() = items.size

  override fun onItemMove(
    fromPosition: Int,
    toPosition: Int,
  ): Boolean {
    if (fromPosition < toPosition) {
      for (i in fromPosition until toPosition) {
        Collections.swap(items, i, i + 1)
      }
    } else {
      for (i in fromPosition downTo toPosition + 1) {
        Collections.swap(items, i, i - 1)
      }
    }
    notifyItemMoved(fromPosition, toPosition)
    return true
  }

  override fun onItemCleared() = itemsClearedListener(items)

  override val isPosterGrid get() = listViewMode.isGrid

  override fun onItemSwiped(viewHolder: RecyclerView.ViewHolder) {
    items.getOrNull(viewHolder.bindingAdapterPosition)?.let(itemsSwipedListener)
  }

  @SuppressLint("ClickableViewAccessibility")
  class ListDetailsItemViewHolder(
    itemView: ListDetailsItemView,
    dragStartListener: ListItemDragListener,
    swipeStartListener: ListItemSwipeListener,
  ) : RecyclerView.ViewHolder(itemView) {
    init {
      itemView.itemDragStartListener = {
        dragStartListener.onListItemDragStarted(this)
      }
      itemView.itemSwipeStartListener = {
        swipeStartListener.onListItemSwipeStarted(this)
      }
    }
  }
}
