package com.michaldrabik.ui_widgets.calendar

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViewsService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CalendarWidgetService : RemoteViewsService() {

  @Inject lateinit var factory: CalendarWidgetViewsFactory.Factory

  override fun onGetViewFactory(intent: Intent?): CalendarWidgetViewsFactory {
    val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID) ?: 0
    return factory.create(widgetId)
  }
}
