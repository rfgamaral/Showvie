package com.michaldrabik.repository.mappers

import com.michaldrabik.common.extensions.toZonedDateTime
import com.michaldrabik.data_remote.mdblist.model.DiscussionPost
import com.michaldrabik.ui_model.Comment
import com.michaldrabik.ui_model.User
import javax.inject.Inject

class CommentMapper @Inject constructor() {

  fun fromNetwork(comment: DiscussionPost) =
    Comment(
      id = comment.id,
      parentId = comment.comment_id ?: -1,
      comment = comment.content,
      userRating = comment.user_rating ?: -1F,
      spoiler = comment.spoiler,
      replies = comment.reply_count,
      createdAt = comment.created_at.toZonedDateTime(),
      updatedAt = comment.updated_at.toZonedDateTime(),
      user = User(comment.user.username, comment.user.avatar_url.orEmpty()),
      isMe = comment.is_owner,
      isLoading = false,
      hasRepliesLoaded = false,
    )
}
