package com.michaldrabik.ui_widgets.progress_movies

import android.content.Intent
import android.widget.RemoteViewsService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Provider

@AndroidEntryPoint
class ProgressMoviesWidgetService : RemoteViewsService() {

  @Inject lateinit var factory: Provider<ProgressMoviesWidgetViewsFactory>

  override fun onGetViewFactory(intent: Intent?) = factory.get()
}
