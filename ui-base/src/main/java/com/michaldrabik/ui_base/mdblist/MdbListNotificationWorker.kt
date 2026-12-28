package com.michaldrabik.ui_base.mdblist

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.notificationManager
import java.util.concurrent.TimeUnit

abstract class MdbListNotificationWorker(
  val context: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(context, workerParams) {

  private fun createBaseNotification(): NotificationCompat.Builder =
    NotificationCompat
      .Builder(applicationContext, createNotificationChannel())
      .setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE)
      .setContentTitle(context.getString(R.string.textMdbListSync))
      .setSmallIcon(R.drawable.ic_notification)
      .setAutoCancel(true)
      .setColor(ContextCompat.getColor(applicationContext, R.color.colorNotificationDark))

  protected fun createProgressNotification(content: String?): Notification =
    createBaseNotification()
      .setContentText(content ?: context.getString(R.string.textMdbListSyncRunning))
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .setOngoing(true)
      .setAutoCancel(false)
      .setProgress(0, 0, true)
      .build()

  protected fun createSuccessNotification(): Notification =
    createBaseNotification()
      .setTimeoutAfter(TimeUnit.SECONDS.toMillis(3))
      .setContentText(context.getString(R.string.textMdbListSyncComplete))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .build()

  protected fun createErrorNotification(
    @StringRes message: Int,
  ): Notification =
    createBaseNotification()
      .setContentTitle(context.getString(R.string.textMdbListSyncError))
      .setContentText(context.getString(message))
      .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(message)))
      .build()

  private fun createNotificationChannel(): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val id = "mdblist_sync"
      val name = context.getString(R.string.textMdbListSync)
      val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_LOW).apply {
        lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        setSound(null, null)
      }
      applicationContext.notificationManager().createNotificationChannel(channel)
      return id
    }
    return ""
  }
}
