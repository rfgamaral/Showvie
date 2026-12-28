package com.michaldrabik.ui_base.fcm

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.notificationManager
import android.app.NotificationChannel as AndroidNotificationChannel

enum class NotificationChannel(
  @StringRes val displayName: Int,
  @StringRes val description: Int,
  val importance: Int,
  val topicName: String,
) {
  GENERAL_INFO(
    R.string.channelGeneral,
    R.string.channelGeneralDescription,
    NotificationManagerCompat.IMPORTANCE_HIGH,
    "general",
  ),
  SHOWS_INFO(
    R.string.channelShows,
    R.string.channelShowsDescription,
    NotificationManagerCompat.IMPORTANCE_DEFAULT,
    "shows",
  ),
  EPISODES_ANNOUNCEMENTS(
    R.string.channelEpisodes,
    R.string.channelEpisodesDescription,
    NotificationManagerCompat.IMPORTANCE_DEFAULT,
    "shows_announcements",
  ),
  MOVIES_ANNOUNCEMENTS(
    R.string.channelMovies,
    R.string.channelMoviesDescription,
    NotificationManagerCompat.IMPORTANCE_DEFAULT,
    "movies_announcements",
  ),
  ;

  companion object {
    fun register(context: Context) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
      val channels = entries.map { channel ->
        AndroidNotificationChannel(channel.name, context.getString(channel.displayName), channel.importance).apply {
          description = context.getString(channel.description)
        }
      }
      context.notificationManager().createNotificationChannels(channels)
    }
  }
}
