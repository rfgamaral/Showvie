package com.michaldrabik.repository

import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.mappers.CommentMapper
import com.michaldrabik.ui_model.Comment
import com.michaldrabik.ui_model.IdTmdb
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CommentsRepository @Inject constructor(
  private val remote: MdbListApi,
  private val session: MdbListSession,
  private val mapper: CommentMapper,
) {

  suspend fun discussion(
    type: String,
    id: IdTmdb,
  ): List<Comment> {
    if (!session.isAuthorized()) return emptyList()
    return remote.discussion(type, id.id).map(mapper::fromNetwork)
  }

  suspend fun loadReplies(commentId: Long) = remote.replies(commentId).map(mapper::fromNetwork)

  suspend fun postComment(
    type: String,
    id: IdTmdb,
    text: String,
    spoiler: Boolean,
  ) = mapper.fromNetwork(remote.postComment(type, id.id, text, spoiler))

  suspend fun postReply(
    comment: Comment,
    text: String,
    spoiler: Boolean,
  ) = mapper.fromNetwork(remote.postReply(comment.getReplyId(), comment.id.takeIf { comment.isReply() }, text, spoiler))

  suspend fun deleteComment(comment: Comment) {
    require(comment.isMe)
    remote.deleteComment(comment.id, comment.isReply())
  }
}
