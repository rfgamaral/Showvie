package com.michaldrabik.ui_base.utilities.extensions

import android.graphics.drawable.Drawable
import android.widget.ImageView
import com.bumptech.glide.R
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.Request
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target

inline fun RequestBuilder<Drawable>.withFailListener(crossinline action: () -> Unit) =
  addListener(object : RequestListener<Drawable?> {
    override fun onLoadFailed(
      e: GlideException?,
      model: Any?,
      target: Target<Drawable?>,
      isFirstResource: Boolean,
    ): Boolean {
      action()
      return false
    }

    override fun onResourceReady(
      resource: Drawable?,
      model: Any,
      target: Target<Drawable?>?,
      dataSource: DataSource,
      isFirstResource: Boolean,
    ): Boolean = false
  })

inline fun RequestBuilder<Drawable>.withSuccessListener(crossinline action: () -> Unit) =
  addListener(object : RequestListener<Drawable?> {
    override fun onLoadFailed(
      e: GlideException?,
      model: Any?,
      target: Target<Drawable?>,
      isFirstResource: Boolean,
    ): Boolean = false

    override fun onResourceReady(
      resource: Drawable?,
      model: Any,
      target: Target<Drawable?>?,
      dataSource: DataSource,
      isFirstResource: Boolean,
    ): Boolean {
      action()
      return false
    }
  })

fun ImageView.reloadOnResize() {
  addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
    val oldWidth = oldRight - oldLeft
    if (oldWidth == 0 || oldWidth == right - left) return@addOnLayoutChangeListener
    post {
      (getTag(R.id.glide_custom_view_target_tag) as? Request)?.run {
        clear()
        begin()
      }
    }
  }
}
