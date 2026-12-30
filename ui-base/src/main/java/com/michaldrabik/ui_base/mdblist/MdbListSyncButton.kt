package com.michaldrabik.ui_base.mdblist

import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec
import com.google.android.material.progressindicator.IndeterminateDrawable
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.colorFromAttr

fun MaterialButton.bindMdbListSync(
  status: MdbListStatus,
  isConfigured: Boolean,
) {
  val isSyncing = status.sync != null
  isEnabled = if (status.isConnected) status.isOnline && !isSyncing else isConfigured
  alpha = if (isEnabled) 1F else 0.6F
  setText(
    when {
      !status.isConnected -> R.string.textSettingsMdbListAuthorizeTitle
      isSyncing -> R.string.textMdbListSyncRunning
      else -> R.string.textMdbListSynchronize
    },
  )
  if (!isSyncing) {
    icon = null
  } else if (icon == null) {
    val style = com.google.android.material.R.style.Widget_Material3_CircularProgressIndicator_ExtraSmall
    val spec = CircularProgressIndicatorSpec(context, null, 0, style)
    spec.indicatorColors = intArrayOf(context.colorFromAttr(R.attr.colorAccent))
    icon = IndeterminateDrawable.createCircularDrawable(context, spec)
  }
}
