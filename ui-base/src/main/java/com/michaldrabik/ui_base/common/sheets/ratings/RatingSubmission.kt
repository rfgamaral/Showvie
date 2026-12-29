package com.michaldrabik.ui_base.common.sheets.ratings

import androidx.work.WorkManager
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.repository.CommentsRepository
import com.michaldrabik.repository.RatingsRepository
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.events.RatingRemindersChanged
import com.michaldrabik.ui_base.events.ReloadData
import com.michaldrabik.ui_base.mdblist.MdbListAccount
import com.michaldrabik.ui_base.mdblist.MdbListRatings
import com.michaldrabik.ui_base.mdblist.quicksync.QuickSyncWorker
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.michaldrabik.ui_model.RatingPrompt
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

class RatingSubmission @Inject constructor(
  private val ratings: RatingsRepository,
  private val comments: CommentsRepository,
  private val account: MdbListAccount,
  private val session: MdbListSession,
  private val remoteRatings: MdbListRatings,
  private val network: NetworkStatusProvider,
  private val workManager: WorkManager,
  private val events: EventsManager,
) {
  private val username = session.username

  suspend fun canComment() =
    network.isOnline() && !session.isRateLimited && session.username == username && ratings.canUpload()

  suspend fun save(
    items: List<RatingsListItem>,
    onPosted: (RatingPrompt) -> Unit = {},
  ): Boolean {
    val posts = items.filter { it.hasComment }
    val scores = items.associate { it.prompt to it.rating }
    val queued = withContext(NonCancellable) {
      ratings.setRatings(scores).also { saved(it, scores.keys.toList()) }
    }
    if (posts.isEmpty()) return true
    val posted = queued && account.syncLock.withLock {
      try {
        if (!canComment()) return@withLock false
        remoteRatings.uploadForComments(posts.associate { it.prompt to it.rating })
        for (item in posts) {
          val prompt = item.prompt
          comments.postComment(prompt.type.name.lowercase(), prompt.id, item.comment.trim(), item.spoiler)
          onPosted(prompt)
        }
        true
      } catch (error: Throwable) {
        rethrowCancellation(error)
        Timber.w(error)
        false
      }
    }
    if (!posted) events.sendEvent(ReloadData)
    return posted
  }

  suspend fun remove(prompt: RatingPrompt) {
    with(prompt) {
      saved(ratings.setRating(id, type.name.lowercase(), null, showId, seasonNumber, episodeNumber))
    }
  }

  private suspend fun saved(
    queued: Boolean,
    rated: List<RatingPrompt> = emptyList(),
  ) {
    if (queued) QuickSyncWorker.schedule(workManager)
    events.sendEvent(RatingRemindersChanged(rated))
  }
}
