package com.michaldrabik.ui_my_movies.mymovies.views

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.michaldrabik.common.Config.SPOILERS_RATINGS_HIDE_SYMBOL
import com.michaldrabik.common.extensions.dateFromMillis
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.ui_base.common.views.MovieView
import com.michaldrabik.ui_base.common.views.compactCollectionRow
import com.michaldrabik.ui_base.utilities.extensions.capitalizeWords
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.gone
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.onLongClick
import com.michaldrabik.ui_base.utilities.extensions.setOutboundRipple
import com.michaldrabik.ui_base.utilities.extensions.visible
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.SortOrder
import com.michaldrabik.ui_model.ratingText
import com.michaldrabik.ui_my_movies.R
import com.michaldrabik.ui_my_movies.databinding.ViewCollectionMovieBinding
import com.michaldrabik.ui_my_movies.mymovies.recycler.MyMoviesItem
import java.util.Locale.ENGLISH

@SuppressLint("SetTextI18n")
class MyMovieAllView : MovieView<MyMoviesItem> {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewCollectionMovieBinding.inflate(LayoutInflater.from(context), this)

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)

    clipChildren = false
    clipToPadding = false

    with(binding) {
      collectionMovieReleaseDate.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_small_2x, 0, 0, 0)
      collectionMovieRoot.onClick { itemClickListener?.invoke(item) }
      collectionMovieRoot.onLongClick { itemLongClickListener?.invoke(item) }
      collectionMovieRoot.setOutboundRipple(
        size = (context.dimenToPx(R.dimen.collectionItemRippleSpace)).toFloat(),
        corner = context.dimenToPx(R.dimen.mediaTileCorner).toFloat(),
      )
    }

    imageLoadCompleteListener = { loadTranslation() }
  }

  override val imageView: ImageView = binding.collectionMovieImage
  override val placeholderView: ImageView = binding.collectionMoviePlaceholder

  private lateinit var item: MyMoviesItem

  private var compact = false

  fun useCompactLayout() {
    compact = true
    with(binding) {
      compactCollectionRow(collectionMovieImage, collectionMoviePlaceholder, collectionMovieYear, collectionMovieTitle)
      collectionMovieDescription.gone()
    }
  }

  override fun bind(item: MyMoviesItem) {
    clear()
    this.item = item

    with(binding) {
      collectionMovieProgress.visibleIf(item.isLoading)
      collectionMovieTitle.text =
        if (item.translation?.title.isNullOrBlank()) {
          item.movie.title
        } else {
          item.translation?.title
        }

      if (!compact) bindDescription(item)
      val showWatchDate = !compact && item.watchDate > 0 && item.watchFormat != null
      collectionMovieReleaseDate.visibleIf(showWatchDate)
      if (showWatchDate) {
        collectionMovieReleaseDate.text = item.watchFormat?.format(dateFromMillis(item.watchDate).toLocalZone())
      }
      bindRating(item)

      collectionMovieYear.visibleIf(item.movie.released != null || item.movie.year > 0)
      collectionMovieYear.text = when {
        item.movie.released != null -> item.dateFormat?.format(item.movie.released)?.capitalizeWords()
        else -> String.format(ENGLISH, "%d", item.movie.year)
      }

      item.userRating?.let {
        collectionMovieUserStarIcon.visible()
        collectionMovieUserRating.visible()
        collectionMovieUserRating.text = it.ratingText()
      }

      if (item.movie.runtime > 0 && item.sortOrder == SortOrder.RUNTIME) {
        collectionMovieRuntimeIcon.visible()
        collectionMovieRuntime.visible()
        collectionMovieRuntime.text = "${item.movie.runtime} ${context.getString(R.string.textMinutesShort)}"
      }
    }
    loadImage(item)
  }

  private fun bindDescription(item: MyMoviesItem) {
    val description =
      if (item.translation?.overview.isNullOrBlank()) {
        item.movie.overview
      } else {
        item.translation?.overview
      }

    with(binding) {
      revealedSpoilers.bind(
        view = collectionMovieDescription,
        itemId = item.movie.tmdbId,
        text = description.orEmpty(),
        isHidden = item.spoilers.isSpoilerHidden,
        isTapToReveal = item.spoilers.isSpoilerTapToReveal,
      )
      collectionMovieDescription.visibleIf(item.movie.overview.isNotBlank())
    }
  }

  private fun bindRating(item: MyMoviesItem) {
    val rating = String.format(ENGLISH, "%.1f", item.movie.rating)

    with(binding) {
      revealedSpoilers.bind(
        view = collectionMovieRating,
        itemId = item.movie.tmdbId,
        text = rating,
        isHidden = item.spoilers.isSpoilerRatingsHidden,
        isTapToReveal = item.spoilers.isSpoilerTapToReveal,
        hiddenText = SPOILERS_RATINGS_HIDE_SYMBOL,
      )
    }
  }

  private fun loadTranslation() {
    if (item.translation == null) {
      missingTranslationListener?.invoke(item)
    }
  }

  private fun clear() {
    with(binding) {
      collectionMovieTitle.text = ""
      collectionMovieDescription.text = ""
      collectionMovieYear.text = ""
      collectionMovieRating.text = ""
      collectionMovieUserRating.gone()
      collectionMovieUserStarIcon.gone()
      collectionMovieRuntime.gone()
      collectionMovieRuntimeIcon.gone()
      collectionMoviePlaceholder.gone()
      Glide.with(this@MyMovieAllView).clear(collectionMovieImage)
    }
  }
}
