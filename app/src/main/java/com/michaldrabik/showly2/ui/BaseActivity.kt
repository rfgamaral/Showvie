package com.michaldrabik.showly2.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.fragment.findNavController
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.fcm.FcmExtra
import com.michaldrabik.showly2.utilities.deeplink.DeepLinkSource
import com.michaldrabik.ui_base.Logger
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_EPISODE_NUMBER
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_MOVIE_ID
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_SEASON_NUMBER
import com.michaldrabik.ui_navigation.java.NavigationArgs.ARG_SHOW_ID
import com.michaldrabik.ui_widgets.BaseWidgetProvider.Companion.EXTRA_MOVIE_ID
import com.michaldrabik.ui_widgets.BaseWidgetProvider.Companion.EXTRA_SHOW_ID
import com.michaldrabik.ui_widgets.search.SearchWidgetProvider

abstract class BaseActivity : AppCompatActivity() {

  private val actionKeys = arrayOf(
    FcmExtra.SHOW_ID.key,
    EXTRA_SHOW_ID,
    EXTRA_MOVIE_ID,
  )

  protected fun findNavHostFragment() = supportFragmentManager.findFragmentById(R.id.navigationHost) as? NavHostFragment

  protected fun openSearch() {
    findNavHostFragment()?.findNavController()?.run {
      if (currentDestination?.id != R.id.searchFragment) navigate(R.id.actionNavigateSearchFragment)
    }
  }

  fun handleNotification(
    extras: Bundle?,
    action: () -> Unit = {},
  ) {
    if (extras == null) return
    if (extras.containsKey(SearchWidgetProvider.EXTRA_WIDGET_SEARCH_CLICK)) {
      openSearch()
      return
    }
    val key = actionKeys.firstOrNull(extras::containsKey) ?: return
    val id = extras.getString(key)?.toLongOrNull()?.takeIf { it > 0 } ?: return
    openTitle(id, isShow = key != EXTRA_MOVIE_ID)
    extras.clear()
    action()
  }

  protected fun openTitle(
    tmdbId: Long,
    isShow: Boolean,
    season: DeepLinkSource.SeasonSource? = null,
  ) {
    val action = if (isShow) R.id.actionNavigateShowDetailsFragment else R.id.actionNavigateMovieDetailsFragment
    val key = if (isShow) ARG_SHOW_ID else ARG_MOVIE_ID
    val bundle = Bundle().apply {
      putLong(key, tmdbId)
      season?.let { putInt(ARG_SEASON_NUMBER, it.season) }
      season?.episode?.let { putInt(ARG_EPISODE_NUMBER, it) }
    }
    try {
      findNavHostFragment()?.findNavController()?.navigate(action, bundle)
    } catch (error: IllegalArgumentException) {
      Logger.record(error, "BaseActivity::openTitle()")
    }
  }
}
