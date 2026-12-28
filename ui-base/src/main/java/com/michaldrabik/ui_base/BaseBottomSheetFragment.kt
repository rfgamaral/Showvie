package com.michaldrabik.ui_base

import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.appcompat.view.ContextThemeWrapper
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.michaldrabik.ui_base.utilities.NavigationHost
import com.michaldrabik.ui_base.utilities.extensions.screenHeight

abstract class BaseBottomSheetFragment(
  @LayoutRes val layoutResId: Int,
) : BottomSheetDialogFragment() {

  override fun onCreateView(
    inflater: LayoutInflater,
    container: ViewGroup?,
    savedInstanceState: Bundle?,
  ): View {
    val contextThemeWrapper = ContextThemeWrapper(requireActivity(), R.style.AppTheme)
    return inflater.cloneInContext(contextThemeWrapper).inflate(layoutResId, container, false)
  }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    expandSheet()
  }

  override fun onStart() {
    super.onStart()
    setupHeight()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    setupHeight()
  }

  protected open fun setupHeight(
    behavior: BottomSheetBehavior<*>,
    screenHeight: Int,
  ) = Unit

  private fun setupHeight() {
    val dialog = dialog as? BottomSheetDialog ?: return
    setupHeight(dialog.behavior, screenHeight())
  }

  protected fun navigateTo(
    @IdRes destination: Int,
    bundle: Bundle? = null,
  ) = (requireActivity() as NavigationHost).findNavControl()?.navigate(destination, bundle)

  protected fun isSheetExpanded(): Boolean {
    val behavior: BottomSheetBehavior<*> = (dialog as BottomSheetDialog).behavior
    return behavior.state == BottomSheetBehavior.STATE_EXPANDED
  }

  protected fun expandSheet() {
    val behavior: BottomSheetBehavior<*> = (dialog as BottomSheetDialog).behavior
    behavior.state = BottomSheetBehavior.STATE_EXPANDED
    behavior.skipCollapsed = true
  }

  protected fun closeSheet() = (requireActivity() as NavigationHost).findNavControl()?.navigateUp()
}
