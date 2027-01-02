package com.michaldrabik.ui_my_shows.common.recycler

import android.view.ViewGroup
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.RecyclerView
import com.michaldrabik.ui_base.BaseAdapter
import com.michaldrabik.ui_base.BaseMovieAdapter
import com.michaldrabik.ui_base.common.ListViewMode
import com.michaldrabik.ui_base.common.ListViewMode.LIST_NORMAL
import com.michaldrabik.ui_base.common.revealedSpoilers
import com.michaldrabik.ui_base.common.views.CollectionPoster
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_my_shows.common.recycler.CollectionListItem.FiltersItem
import com.michaldrabik.ui_my_shows.common.recycler.CollectionListItem.ShowItem
import com.michaldrabik.ui_my_shows.common.views.CollectionShowFiltersView
import com.michaldrabik.ui_my_shows.common.views.CollectionShowView

class CollectionAdapter(
  private val changeLayout: () -> Unit,
  listChangeListener: () -> Unit,
  private val itemClickListener: (CollectionListItem) -> Unit,
  private val itemLongClickListener: (CollectionListItem) -> Unit,
  private val sortChipClickListener: (SortOrder, SortType) -> Unit,
  private val upcomingChipClickListener: () -> Unit,
  private val networksChipClickListener: () -> Unit,
  private val genresChipClickListener: () -> Unit,
  private val missingImageListener: (CollectionListItem, Boolean) -> Unit,
  private val missingTranslationListener: (CollectionListItem) -> Unit,
  private val upcomingChipVisible: Boolean = true,
) : BaseAdapter<CollectionListItem>(
    listChangeListener = listChangeListener,
  ) {

  companion object {
    private const val VIEW_TYPE_POSTER = 4
    private const val VIEW_TYPE_COMPACT = 5
    private const val VIEW_TYPE_SHOW = 1
    private const val VIEW_TYPE_FILTERS = 2
  }

  override val asyncDiffer = AsyncListDiffer(this, CollectionItemDiffCallback())

  var listViewMode: ListViewMode = LIST_NORMAL
    set(value) {
      field = value
      notifyItemRangeChanged(0, asyncDiffer.currentList.size)
    }

  override fun onCreateViewHolder(
    parent: ViewGroup,
    viewType: Int,
  ) = when (viewType) {
    VIEW_TYPE_POSTER -> CollectionPoster(parent)
    VIEW_TYPE_SHOW, VIEW_TYPE_COMPACT -> BaseMovieAdapter.BaseViewHolder(
      CollectionShowView(parent.context).apply {
        revealedSpoilers = parent.revealedSpoilers()
        if (viewType == VIEW_TYPE_COMPACT) useCompactLayout()
        itemClickListener = this@CollectionAdapter.itemClickListener
        itemLongClickListener = this@CollectionAdapter.itemLongClickListener
        missingImageListener = this@CollectionAdapter.missingImageListener
        missingTranslationListener = this@CollectionAdapter.missingTranslationListener
      },
    )
    VIEW_TYPE_FILTERS -> BaseMovieAdapter.BaseViewHolder(
      CollectionShowFiltersView(parent.context).apply {
        onSortChipClicked = this@CollectionAdapter.sortChipClickListener
        onFilterUpcomingClicked = this@CollectionAdapter.upcomingChipClickListener
        onNetworksChipClick = this@CollectionAdapter.networksChipClickListener
        onGenresChipClick = this@CollectionAdapter.genresChipClickListener
        isUpcomingChipVisible = upcomingChipVisible
      },
    )
    else -> throw IllegalStateException()
  }

  override fun onBindViewHolder(
    holder: RecyclerView.ViewHolder,
    position: Int,
  ) {
    when (val item = asyncDiffer.currentList[position]) {
      is FiltersItem -> {
        (holder.itemView as CollectionShowFiltersView).bind(item, listViewMode, changeLayout)
      }
      is ShowItem -> {
        if (holder is CollectionPoster) {
          holder.bind(
            title = item.translation?.title?.takeIf { it.isNotBlank() } ?: item.show.title,
            showTitle = listViewMode == ListViewMode.GRID_TITLES,
            image = item.image,
            isMovie = false,
            isLoading = item.isLoading,
            onClick = { itemClickListener(item) },
            onLongClick = { itemLongClickListener(item) },
            loadImage = { missingImageListener(item, true) },
            loadTranslation = { if (item.translation == null) missingTranslationListener(item) },
          )
        } else {
          (holder.itemView as CollectionShowView).bind(item)
        }
      }
    }
  }

  override fun getItemViewType(position: Int) =
    when (asyncDiffer.currentList[position]) {
      is ShowItem -> when (listViewMode) {
        LIST_NORMAL -> VIEW_TYPE_SHOW
        ListViewMode.LIST_COMPACT -> VIEW_TYPE_COMPACT
        ListViewMode.GRID_TITLES, ListViewMode.GRID_POSTERS -> VIEW_TYPE_POSTER
      }
      is FiltersItem -> VIEW_TYPE_FILTERS
      else -> throw IllegalStateException()
    }
}
