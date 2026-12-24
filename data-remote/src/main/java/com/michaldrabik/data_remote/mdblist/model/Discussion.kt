package com.michaldrabik.data_remote.mdblist.model

data class DiscussionPost(
  val id: Long,
  val comment_id: Long?,
  val user: Author,
  val content: String,
  val spoiler: Boolean,
  val user_rating: Float?,
  val reply_count: Long = 0,
  val created_at: String,
  val updated_at: String?,
  val is_owner: Boolean,
) {
  data class Author(
    val username: String,
    val avatar_url: String?,
  )
}

internal data class DiscussionPage(
  val comments: List<DiscussionPost> = emptyList(),
  val replies: List<DiscussionPost> = emptyList(),
  val has_more: Boolean,
)

internal data class Message(
  val content: String,
  val spoiler: Boolean,
  val parent_reply_id: Long? = null,
) {
  init {
    require(content.isNotBlank() && content.length <= 5000)
  }
}

internal data class Posted(
  val comment: DiscussionPost?,
  val reply: DiscussionPost?,
)

internal data class Deleted(
  val deleted: Boolean,
)
