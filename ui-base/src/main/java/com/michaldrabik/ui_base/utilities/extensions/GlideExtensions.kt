package com.michaldrabik.ui_base.utilities.extensions

import android.graphics.drawable.Drawable
import android.widget.ImageView
import com.bumptech.glide.R
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.Request
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.DrawableCrossFadeFactory
import com.bumptech.glide.request.transition.NoTransition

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

fun fadeIfDownloaded(duration: Int): DrawableTransitionOptions {
  val fade = DrawableCrossFadeFactory.Builder(duration).build()
  return DrawableTransitionOptions.with { source, isFirst ->
    if (source == DataSource.REMOTE) fade.build(source, isFirst) else NoTransition.get()
  }
}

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
