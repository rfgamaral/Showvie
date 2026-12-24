package com.michaldrabik.ui_widgets.search

import android.app.PendingIntent
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.app.PendingIntent.FLAG_UPDATE_CURRENT
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.michaldrabik.common.Config.HOST_ACTIVITY_NAME
import com.michaldrabik.repository.settings.SettingsWidgetsRepository
import com.michaldrabik.ui_model.WidgetTheme
import com.michaldrabik.ui_widgets.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SearchWidgetProvider : AppWidgetProvider() {

  companion object {
    const val EXTRA_WIDGET_SEARCH_CLICK = "EXTRA_WIDGET_SEARCH_CLICK"

    fun requestUpdate(
      context: Context,
      settings: SettingsWidgetsRepository,
    ) {
      val layout = when (settings.widgetsTheme) {
        WidgetTheme.DARK -> R.layout.widget_search_night
        WidgetTheme.LIGHT -> R.layout.widget_search_day
        WidgetTheme.SYSTEM -> R.layout.widget_search_system
      }
      val remoteViews = RemoteViews(context.packageName, layout).apply {
        val intent = Intent().apply {
          setClassName(context, HOST_ACTIVITY_NAME)
          putExtra(EXTRA_WIDGET_SEARCH_CLICK, true)
        }
        val pendingIntent = PendingIntent.getActivity(context, 2, intent, FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT)
        setOnClickPendingIntent(R.id.searchWidgetRoot, pendingIntent)
        setInt(R.id.searchWidgetBackground, "setImageAlpha", 255 * (100 - settings.widgetsTransparency) / 100)
      }
      val provider = ComponentName(context, SearchWidgetProvider::class.java)
      AppWidgetManager.getInstance(context).updateAppWidget(provider, remoteViews)
    }
  }

  @Inject lateinit var settings: SettingsWidgetsRepository

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray?,
  ) {
    requestUpdate(context, settings)
  }
}
