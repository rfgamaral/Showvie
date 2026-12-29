package com.michaldrabik.ui_base.common.sheets.ratings

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.databinding.ViewRateListItemBinding
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_model.ratingText

class RatingsListAdapter(
  private val onEdit: (RatingPrompt, (RatingsListItem) -> RatingsListItem) -> Unit,
  private val onOpen: (RatingPrompt) -> Unit,
) : ListAdapter<RatingsListItem, RatingsListAdapter.ViewHolder>(DiffCallback) {

  private var canComment = false
  private var loading = false

  fun render(state: RatingsListUiState) {
    val enabled = state.canComment || state.hasComments
    if (enabled != canComment || loading != state.isLoading) {
      loading = state.isLoading
      canComment = enabled
      notifyItemRangeChanged(0, itemCount)
    }
    submitList(state.items)
  }

  override fun onCreateViewHolder(
    parent: ViewGroup,
    viewType: Int,
  ) = ViewHolder(ViewRateListItemBinding.inflate(LayoutInflater.from(parent.context), parent, false))

  override fun onBindViewHolder(
    holder: ViewHolder,
    position: Int,
  ) {
    val item = getItem(position)
    val prompt = item.prompt
    with(holder.binding) {
      val subtitle = prompt.subtitle(root.context)
      rateListItemPoster.loadPoster(prompt)
      rateListItemTitle.text = prompt.title
      rateListItemSubtitle.text = subtitle
      rateListItemSubtitle.visibleIf(subtitle != null)
      listOf(rateListItemPoster, rateListItemName).onClick { if (!loading) onOpen(prompt) }
      rateListItemValue.text = item.rating.takeIf { it > 0 }.ratingText()
      rateListItemStars.isEnabled = !loading
      rateListItemStars.setRating(item.rating)
      rateListItemStars.onRatingSelected = { score -> onEdit(prompt) { it.copy(rating = score) } }

      val available = canComment && prompt.type != RatingType.SEASON
      val expanded = available && (item.expanded || item.hasComment)
      rateListItemAddComment.apply {
        visibleIf(available, gone = !canComment)
        isEnabled = !loading
        val title = listOfNotNull(prompt.title, subtitle).joinToString(", ")
        contentDescription = context.getString(R.string.textRatingCommentOn, title)
        setColorFilter(context.colorFromAttr(if (expanded) R.attr.colorAccent else android.R.attr.textColorSecondary))
        setOnClickListener {
          if (expanded && rateListItemComment.ratingCommentInput.text.isBlank()) {
            holder.editor.hideKeyboard()
            onEdit(prompt) { it.copy(expanded = false, comment = "", spoiler = false) }
          } else if (expanded) {
            holder.editor.focus()
          } else {
            holder.focusOnBind = true
            onEdit(prompt) { it.copy(expanded = true) }
          }
        }
      }
      holder.editor.bind(item, expanded, !loading) { text, spoiler ->
        onEdit(prompt) { it.copy(comment = text, spoiler = spoiler, expanded = true) }
      }
      if (holder.focusOnBind && expanded) holder.editor.focus()
      holder.focusOnBind = false
    }
  }

  class ViewHolder(
    val binding: ViewRateListItemBinding,
  ) : RecyclerView.ViewHolder(binding.root) {
    internal val editor = RatingCommentEditor(binding.rateListItemComment, inline = false)
    var focusOnBind = false
  }

  private object DiffCallback : DiffUtil.ItemCallback<RatingsListItem>() {
    override fun areItemsTheSame(
      oldItem: RatingsListItem,
      newItem: RatingsListItem,
    ) = oldItem.prompt == newItem.prompt

    override fun areContentsTheSame(
      oldItem: RatingsListItem,
      newItem: RatingsListItem,
    ) = oldItem.rating == newItem.rating && oldItem.expanded == newItem.expanded
  }
}
