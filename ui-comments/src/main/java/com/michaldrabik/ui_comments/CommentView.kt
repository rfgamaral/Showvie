package com.michaldrabik.ui_comments

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import androidx.constraintlayout.widget.ConstraintLayout
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.expandTouch
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_comments.databinding.ViewCommentBinding
import com.michaldrabik.ui_model.Comment
import com.michaldrabik.ui_model.ratingText
import java.time.format.DateTimeFormatter

class CommentView : ConstraintLayout {

  constructor(context: Context) : super(context)
  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
  constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

  private val binding = ViewCommentBinding.inflate(LayoutInflater.from(context), this)

  private val colorTextPrimary by lazy { context.colorFromAttr(android.R.attr.textColorPrimary) }
  private val colorTextSecondary by lazy { context.colorFromAttr(android.R.attr.textColorSecondary) }
  private val colorTextAccent by lazy { context.colorFromAttr(android.R.attr.colorAccent) }
  private val commentSpace by lazy { context.dimenToPx(R.dimen.commentViewSpace) }

  init {
    layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    with(binding) {
      arrayOf(commentReplies, commentRepliesCount).forEach {
        with(it) {
          expandTouch()
          onClick {
            if (!comment.isLoading) {
              onRepliesClickListener?.invoke(comment)
            }
          }
        }
      }
      commentReply.onClick { onReplyClickListener?.invoke(comment) }
      commentDelete.onClick { onDeleteClickListener?.invoke(comment) }
    }
  }

  lateinit var revealedSpoilers: RevealedSpoilers

  var onRepliesClickListener: ((Comment) -> Unit)? = null
  var onReplyClickListener: ((Comment) -> Unit)? = null
  var onDeleteClickListener: ((Comment) -> Unit)? = null

  private lateinit var comment: Comment

  @SuppressLint("SetTextI18n", "DefaultLocale")
  fun bind(
    comment: Comment,
    dateFormat: DateTimeFormatter?,
  ) {
    clear()
    this.comment = comment

    with(binding) {
      commentSpacer.setGuidelineBegin(if (comment.isReply()) commentSpace else 0)
      commentHeader.text = context.getString(R.string.textCommentedOn, comment.user.username)
      commentDate.text = (comment.updatedAt ?: comment.createdAt)?.toLocalZone()?.let { dateFormat?.format(it) }

      if (comment.isMe) {
        commentDate.setTextColor(colorTextAccent)
        commentHeader.setTextColor(colorTextAccent)
      }

      commentRating.visibleIf(comment.userRating > 0)
      commentRating.text = comment.userRating.ratingText()
      commentReplies.visibleIf(comment.replies > 0 && !comment.isLoading && !comment.hasRepliesLoaded)
      commentRepliesCount.visibleIf(comment.replies > 0 && !comment.isLoading && !comment.hasRepliesLoaded)
      commentRepliesCount.text = comment.replies.toString()
      commentProgress.visibleIf(comment.isLoading)
      commentSpacerLine.visibleIf(comment.isReply())
      commentReply.visibleIf(!comment.isLoading)
      commentDelete.visibleIf(comment.isMe && comment.replies == 0L && !comment.isLoading)

      if (comment.hasSpoilers()) {
        commentText.setTypeface(null, Typeface.BOLD_ITALIC)
        commentText.setTextColor(colorTextSecondary)
      }
      revealedSpoilers.bind(
        view = commentText,
        itemId = comment.parentId to comment.id,
        text = comment.comment,
        isHidden = comment.hasSpoilers(),
        isTapToReveal = true,
        hiddenText = context.getString(R.string.textSpoilersWarning),
        onRevealed = {
          commentText.setTypeface(null, Typeface.NORMAL)
          commentText.setTextColor(colorTextPrimary)
          commentText.setOnClickListener(null)
          commentText.setTextIsSelectable(true)
        },
      )

      if (comment.user.avatarUrl.isNotEmpty()) {
        Glide
          .with(this@CommentView)
          .load(comment.user.avatarUrl)
          .placeholder(R.drawable.ic_person_placeholder)
          .transform(CircleCrop())
          .into(commentImage)
      }
    }
  }

  private fun clear() {
    with(binding) {
      commentText.setOnClickListener(null)
      commentText.setTextIsSelectable(false)
      commentText.setTypeface(null, Typeface.NORMAL)
      commentText.setTextColor(colorTextPrimary)
      commentDate.setTextColor(colorTextSecondary)
      commentHeader.setTextColor(colorTextSecondary)
      Glide.with(this@CommentView).clear(commentImage)
    }
  }
}
