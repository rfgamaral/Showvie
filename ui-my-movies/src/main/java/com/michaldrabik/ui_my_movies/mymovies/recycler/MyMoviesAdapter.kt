package com.michaldrabik.ui_my_movies.mymovies.recycler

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
import com.michaldrabik.ui_my_movies.mymovies.recycler.MyMoviesItem.Type
import com.michaldrabik.ui_my_movies.mymovies.views.MyMovieAllView
import com.michaldrabik.ui_my_movies.mymovies.views.MyMovieHeaderView
import com.michaldrabik.ui_my_movies.mymovies.views.MyMoviesRecentsView

class MyMoviesAdapter(
  private val changeLayout: () -> Unit,
  private val itemClickListener: (MyMoviesItem) -> Unit,
  private val itemLongClickListener: (MyMoviesItem) -> Unit,
  private val missingImageListener: (MyMoviesItem, Boolean) -> Unit,
  private val missingTranslationListener: (MyMoviesItem) -> Unit,
  private val onSortOrderClickListener: (SortOrder, SortType) -> Unit,
  private val onGenresClickListener: () -> Unit,
  listChangeListener: (() -> Unit),
) : BaseMovieAdapter<MyMoviesItem>(
    listChangeListener = listChangeListener,
  ) {

  companion object {
    private const val VIEW_TYPE_POSTER = 4
    private const val VIEW_TYPE_COMPACT = 5
    private const val VIEW_TYPE_HEADER = 1
    private const val VIEW_TYPE_MOVIE_ITEM = 2
    private const val VIEW_TYPE_RECENTS_SECTION = 3
  }

  init {
    stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
  }

  override val asyncDiffer = AsyncListDiffer(this, MyMoviesItemDiffCallback())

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
    VIEW_TYPE_HEADER -> BaseViewHolder(MyMovieHeaderView(parent.context))
    VIEW_TYPE_RECENTS_SECTION -> BaseViewHolder(MyMoviesRecentsView(parent.context))
    VIEW_TYPE_MOVIE_ITEM, VIEW_TYPE_COMPACT -> BaseAdapter.BaseViewHolder(
      MyMovieAllView(parent.context).apply {
        revealedSpoilers = parent.revealedSpoilers()
        if (viewType == VIEW_TYPE_COMPACT) useCompactLayout()
        itemClickListener = this@MyMoviesAdapter.itemClickListener
        itemLongClickListener = this@MyMoviesAdapter.itemLongClickListener
        missingImageListener = this@MyMoviesAdapter.missingImageListener
        missingTranslationListener = this@MyMoviesAdapter.missingTranslationListener
      },
    )
    else -> throw IllegalStateException()
  }

  override fun onBindViewHolder(
    holder: RecyclerView.ViewHolder,
    position: Int,
  ) {
    val item = asyncDiffer.currentList[position]
    when (holder.itemViewType) {
      VIEW_TYPE_HEADER -> (holder.itemView as MyMovieHeaderView).bind(
        item.header!!,
        onSortOrderClickListener,
        onGenresClickListener,
        listViewMode,
        changeLayout,
      )
      VIEW_TYPE_RECENTS_SECTION -> (holder.itemView as MyMoviesRecentsView).bind(
        item.recentsSection!!,
        itemClickListener,
        itemLongClickListener,
      )
      VIEW_TYPE_POSTER -> (holder as CollectionPoster).bind(
        title = item.translation?.title?.takeIf { it.isNotBlank() } ?: item.movie.title,
        showTitle = listViewMode == ListViewMode.GRID_TITLES,
        image = item.image,
        isMovie = true,
        isLoading = item.isLoading,
        onClick = { itemClickListener(item) },
        onLongClick = { itemLongClickListener(item) },
        loadImage = { missingImageListener(item, true) },
        loadTranslation = { if (item.translation == null) missingTranslationListener(item) },
      )
      VIEW_TYPE_MOVIE_ITEM, VIEW_TYPE_COMPACT -> (holder.itemView as MyMovieAllView).bind(item)
    }
  }

  override fun getItemViewType(position: Int) =
    when (asyncDiffer.currentList[position].type) {
      Type.HEADER -> VIEW_TYPE_HEADER
      Type.ALL_MOVIES_ITEM -> when (listViewMode) {
        LIST_NORMAL -> VIEW_TYPE_MOVIE_ITEM
        ListViewMode.LIST_COMPACT -> VIEW_TYPE_COMPACT
        ListViewMode.GRID_TITLES, ListViewMode.GRID_POSTERS -> VIEW_TYPE_POSTER
      }
      Type.RECENT_MOVIES -> VIEW_TYPE_RECENTS_SECTION
    }
}
