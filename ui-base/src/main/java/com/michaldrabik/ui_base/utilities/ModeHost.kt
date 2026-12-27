package com.michaldrabik.ui_base.utilities

import com.michaldrabik.common.Mode
import com.michaldrabik.common.TrackingMode

interface ModeHost {
  val trackingMode: TrackingMode

  fun setMode(
    mode: Mode,
    force: Boolean = false,
  )

  fun getMode(): Mode
}
