package com.michaldrabik.ui_widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

abstract class BaseWidgetProvider : AppWidgetProvider() {

  companion object {
    private const val MAX_COLLECTION_ROWS = 48
    const val ACTION_CLICK = "ACTION_CLICK"
    const val EXTRA_MODE_CLICK = "EXTRA_MODE_CLICK"
    const val EXTRA_SHOW_ID = "EXTRA_SHOW_ID"
    const val EXTRA_MOVIE_ID = "EXTRA_MOVIE_ID"
  }

  @Inject lateinit var settingsRepository: SettingsRepository
  protected lateinit var settings: Settings

  abstract fun getLayoutResId(): Int

  protected fun getBackgroundResId() =
    when (settingsRepository.widgets.widgetsTransparency) {
      25 -> R.drawable.bg_widget_75
      50 -> R.drawable.bg_widget_50
      75 -> R.drawable.bg_widget_25
      100 -> R.drawable.bg_widget_0
      else -> R.drawable.bg_widget
    }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray?,
  ) {
    if (appWidgetIds == null || appWidgetIds.isEmpty()) return
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        settings = settingsRepository.load()
        for (id in appWidgetIds) updateWidget(context.applicationContext, appWidgetManager, id)
      } catch (error: Exception) {
        Timber.e(error, "Unable to update widgets")
      } finally {
        pending.finish()
      }
    }
  }

  protected abstract fun updateWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    widgetId: Int,
  )

  protected fun AppWidgetManager.updateCollection(
    widgetId: Int,
    views: RemoteViews,
    listId: Int,
    service: Intent,
    load: () -> RemoteViewsService.RemoteViewsFactory,
  ) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
      views.setRemoteAdapter(listId, service)
      updateAppWidget(widgetId, views)
      notifyAppWidgetViewDataChanged(widgetId, listId)
      return
    }

    val factory = load()
    factory.onDataSetChanged()
    val collection = RemoteViews.RemoteCollectionItems
      .Builder()
      .setViewTypeCount(factory.viewTypeCount)
      .setHasStableIds(factory.hasStableIds())
    repeat(minOf(factory.count, MAX_COLLECTION_ROWS)) { position ->
      collection.addItem(factory.getItemId(position), factory.getViewAt(position))
    }
    views.setRemoteAdapter(listId, collection.build())
    updateAppWidget(widgetId, views)
  }
}
