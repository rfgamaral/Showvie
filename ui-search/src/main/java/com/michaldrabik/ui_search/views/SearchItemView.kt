package com.michaldrabik.ui_search.views

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.michaldrabik.ui_base.common.views.ShowView
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.onLongClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_search.R
import com.michaldrabik.ui_search.databinding.ViewShowSearchBinding
import com.michaldrabik.ui_search.recycler.SearchListItem

@SuppressLint("SetTextI18n")
class SearchItemView : ShowView<SearchListItem> {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val view = ViewShowSearchBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    with(view.showSearchRoot) {
      onClick { itemClickListener?.invoke(item) }
      onLongClick { itemLongClickListener?.invoke(item) }
    }
  }

  private val spaceNano by lazy { context.dimenToPx(R.dimen.spaceNano).toFloat() }

  override val imageView: ImageView = view.showSearchImage
  override val placeholderView: ImageView = view.showSearchPlaceholder

  private lateinit var item: SearchListItem

  override fun bind(item: SearchListItem) {
    clear()
    this.item = item
    with(view) {
      showSearchTitle.text =
        if (item.translation?.title.isNullOrBlank()) {
          item.title
        } else {
          item.translation?.title
        }

      bindDescription(item)

      val year = if (item.year > 0) item.year.toString() else ""
      showSearchNetwork.text = when {
        item.network.isBlank() -> year
        item.year > 0 -> context.getString(R.string.textNetwork, year, item.network)
        else -> item.network
      }

      showSearchBadge.visibleIf(item.isFollowed)
      showSearchWatchlistBadge.visibleIf(item.isWatchlist)

      showSearchPlaceholder.setImageResource(if (item.isMovie) R.drawable.ic_film else R.drawable.ic_television)
      showSearchIcon.setImageResource(if (item.isMovie) R.drawable.ic_film else R.drawable.ic_television)
      showSearchNetwork.translationY = if (item.isMovie) 0F else spaceNano
      loadImage(item)
    }
  }

  private fun bindDescription(item: SearchListItem) {
    with(view) {
      var isSpoilerHidden = false
      val overview = if (item.translation?.overview.isNullOrBlank()) {
        item.overview
      } else {
        item.translation?.overview
      }

      if (item.isShow) {
        val isMyHidden = item.spoilers.isMyShowsHidden && item.isFollowed
        val isWatchlistHidden = item.spoilers.isWatchlistShowsHidden && item.isWatchlist
        val isHiddenHidden = item.spoilers.isHiddenShowsHidden && item.isHidden
        val isNotCollectedHidden = item.spoilers.isNotCollectedShowsHidden &&
          (!item.isFollowed && !item.isWatchlist && !item.isHidden)
        if (isMyHidden || isWatchlistHidden || isHiddenHidden || isNotCollectedHidden) {
          isSpoilerHidden = true
        }
      }

      if (item.isMovie) {
        val isMyHidden = item.spoilers.isMyMoviesHidden && item.isFollowed
        val isWatchlistHidden = item.spoilers.isWatchlistMoviesHidden && item.isWatchlist
        val isHiddenHidden = item.spoilers.isHiddenMoviesHidden && item.isHidden
        val isNotCollectedHidden = item.spoilers.isNotCollectedMoviesHidden &&
          (!item.isFollowed && !item.isWatchlist && !item.isHidden)
        if (isMyHidden || isWatchlistHidden || isHiddenHidden || isNotCollectedHidden) {
          isSpoilerHidden = true
        }
      }

      showSearchDescription.visibleIf(item.overview.isNotBlank())
      revealedSpoilers.bind(
        view = showSearchDescription,
        itemId = item.show.tmdbId to item.movie.tmdbId,
        text = overview.orEmpty(),
        isHidden = isSpoilerHidden,
        isTapToReveal = item.spoilers.isTapToReveal,
      )
    }
  }

  private fun clear() {
    with(view) {
      showSearchTitle.text = ""
      showSearchDescription.text = ""
      showSearchNetwork.text = ""
      showSearchPlaceholder.gone()
      showSearchBadge.gone()
      Glide.with(this@SearchItemView).clear(showSearchImage)
    }
  }
}
