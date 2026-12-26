package com.michaldrabik.ui_base.common.sheets.ratings

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.michaldrabik.ui_base.databinding.ViewRateListItemBinding
import com.michaldrabik.ui_model.ratingText
import com.michaldrabik.ui_model.RatingPrompt

class RatingsListAdapter(
  private val onRatingSelected: (RatingPrompt, Float) -> Unit,
) : ListAdapter<RatingsListItem, RatingsListAdapter.ViewHolder>(DiffCallback) {

  override fun onCreateViewHolder(
    parent: ViewGroup,
    viewType: Int,
  ) = ViewHolder(ViewRateListItemBinding.inflate(LayoutInflater.from(parent.context), parent, false))

  override fun onBindViewHolder(
    holder: ViewHolder,
    position: Int,
  ) {
    val (prompt, rating) = getItem(position)
    with(holder.binding) {
      rateListItemPoster.loadPoster(prompt)
      rateListItemTitle.text = prompt.title
      rateListItemSubtitle.text = prompt.subtitle(root.context)
      rateListItemValue.text = rating.takeIf { it > 0 }.ratingText()
      rateListItemStars.setRating(rating)
      rateListItemStars.onRatingSelected = { onRatingSelected(prompt, it) }
    }
  }

  class ViewHolder(
    val binding: ViewRateListItemBinding,
  ) : RecyclerView.ViewHolder(binding.root)

  private object DiffCallback : DiffUtil.ItemCallback<RatingsListItem>() {
    override fun areItemsTheSame(
      oldItem: RatingsListItem,
      newItem: RatingsListItem,
    ) = oldItem.prompt == newItem.prompt

    override fun areContentsTheSame(
      oldItem: RatingsListItem,
      newItem: RatingsListItem,
    ) = oldItem == newItem
  }
}
