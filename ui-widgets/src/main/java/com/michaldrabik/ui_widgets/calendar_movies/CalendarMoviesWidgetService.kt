package com.michaldrabik.ui_widgets.calendar_movies

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViewsService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CalendarMoviesWidgetService : RemoteViewsService() {

  @Inject lateinit var factory: CalendarMoviesWidgetViewsFactory.Factory

  override fun onGetViewFactory(intent: Intent?): CalendarMoviesWidgetViewsFactory {
    val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID) ?: 0
    return factory.create(widgetId)
  }
}
