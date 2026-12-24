package com.michaldrabik.ui_base.utilities.extensions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.events.MessageEvent
import com.michaldrabik.ui_model.IdImdb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun Context.openWebUrl(url: String): String? {
  val i = Intent(Intent.ACTION_VIEW)
  val uri = Uri.parse(url)
  if (uri.scheme !in setOf("https", "http")) return null
  i.data = uri
  if (uri.host?.removePrefix("www.") in setOf("mdblist.com", "themoviedb.org", "imdb.com")) {
    val browser = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).resolveActivity(packageManager)
    if (browser != null && browser.packageName != "android") i.setPackage(browser.packageName)
  }
  return try {
    startActivity(i)
    url
  } catch (error: ActivityNotFoundException) {
    null
  }
}

fun Context.openImdbUrl(idImdb: IdImdb): String? {
  val i = Intent(Intent.ACTION_VIEW)
  i.data = Uri.parse("imdb:///title/${idImdb.id}")
  return try {
    startActivity(i)
    i.data?.toString()
  } catch (e: ActivityNotFoundException) {
    // IMDb App not installed. Start in web browser
    openWebUrl("http://www.imdb.com/title/${idImdb.id}")
  }
}

fun Fragment.openWebUrl(url: String) = requireContext().openWebUrl(url)

fun Fragment.openImdbUrl(id: IdImdb) = requireContext().openImdbUrl(id)

fun View.openWebUrl(url: String) = context.openWebUrl(url)

fun Fragment.openMdbListSignIn(
  session: MdbListSession,
  onError: (MessageEvent) -> Unit,
) {
  viewLifecycleOwner.lifecycleScope.launch {
    try {
      val url = withContext(Dispatchers.IO) { session.createAuthorizeUrl() }
      openWebUrl(url) ?: onError(MessageEvent.Error(R.string.errorCouldNotFindApp))
    } catch (error: Exception) {
      rethrowCancellation(error)
      onError(MessageEvent.Error(R.string.errorMdbListAuthorization))
    }
  }
}
