package com.michaldrabik.ui_base.mdblist

import android.content.SharedPreferences
import com.michaldrabik.common.extensions.dateFromMillis
import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.common.extensions.toLocalZone
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.events.EventsManager
import com.michaldrabik.ui_base.network.NetworkStatusProvider
import com.michaldrabik.ui_base.utilities.extensions.capitalizeWords
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import java.time.LocalDate
import java.util.concurrent.TimeUnit.SECONDS
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

data class MdbListStatus(
  val isConnected: Boolean,
  val isOnline: Boolean,
  val sync: Sync?,
  val lastSync: String?,
  val limitedUntil: String?,
  val isFailed: Boolean,
  val isUploadChanged: Boolean,
  val hasPendingUploads: Boolean,
) {
  data class Sync(
    val isUpload: Boolean,
    val step: String? = null,
  )
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class MdbListSyncStatus @Inject constructor(
  private val session: MdbListSession,
  private val uploads: MdbListUploads,
  private val dateFormatProvider: DateFormatProvider,
  @Named("networkPreferences") private val preferences: SharedPreferences,
  network: NetworkStatusProvider,
  events: EventsManager,
) {
  internal val sync = MutableStateFlow<MdbListStatus.Sync?>(null)

  val status = combine(
    session.account,
    network.status,
    sync,
    events.events.map { }.onStart { emit(Unit) },
  ) { account, isOnline, sync, _ ->
    val lastSync = preferences.getLong(MdbListSyncWorker.KEY_LAST_SYNC_TIMESTAMP, 0)
    val failure = preferences.getString(MdbListSyncWorker.LAST_FAILED, null)
    MdbListStatus(
      isConnected = account != null,
      isOnline = isOnline,
      sync = sync,
      lastSync = if (lastSync > 0) formatDate(lastSync) else null,
      limitedUntil = if (session.isRateLimited) formatDate(limitEnd(), timeOnly = true) else null,
      isFailed = failure == MdbListSyncWorker.FAILED,
      isUploadChanged = failure == MdbListSyncWorker.UPLOAD_CHANGED,
      hasPendingUploads = uploads.hasPendingUploads(),
    )
  }.transformLatest {
    emit(it)
    if (it.limitedUntil != null) {
      delay(limitEnd() - nowUtcMillis())
      emit(it.copy(limitedUntil = null))
    }
  }.distinctUntilChanged()

  private fun limitEnd() = SECONDS.toMillis(session.retryAt)

  private fun formatDate(
    millis: Long,
    timeOnly: Boolean = false,
  ): String {
    val date = dateFromMillis(millis).toLocalZone()
    val isToday = date.toLocalDate() == LocalDate.now()
    val format = with(dateFormatProvider) { if (timeOnly || isToday) loadTimeFormat() else loadShortDayFormat() }
    return format.format(date).capitalizeWords()
  }
}
