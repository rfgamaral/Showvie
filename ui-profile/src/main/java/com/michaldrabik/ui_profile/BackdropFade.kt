package com.michaldrabik.ui_profile

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import java.security.MessageDigest

data class BackdropFade(
  private val background: Int,
) : BitmapTransformation() {

  override fun transform(
    pool: BitmapPool,
    toTransform: Bitmap,
    outWidth: Int,
    outHeight: Int,
  ): Bitmap {
    val result = pool.get(toTransform.width, toTransform.height, Bitmap.Config.ARGB_8888)
    val colors = intArrayOf(
      ColorUtils.setAlphaComponent(background, 100),
      ColorUtils.setAlphaComponent(background, 140),
      background,
    )
    val paint = Paint()
    paint.shader = LinearGradient(0F, 0F, 0F, result.height.toFloat(), colors, null, Shader.TileMode.CLAMP)
    with(Canvas(result)) {
      drawBitmap(toTransform, 0F, 0F, null)
      drawPaint(paint)
    }
    return result
  }

  override fun updateDiskCacheKey(messageDigest: MessageDigest) {
    messageDigest.update("BackdropFade$background".toByteArray())
  }
}
