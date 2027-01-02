package com.michaldrabik.ui_base.common

import android.view.View
import android.widget.TextView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import com.michaldrabik.common.Config.SPOILERS_HIDE_SYMBOL
import com.michaldrabik.common.Config.SPOILERS_REGEX
import com.michaldrabik.ui_base.utilities.extensions.onClick

class RevealedSpoilers : ViewModel() {

  private val revealed = mutableSetOf<Any>()

  fun isRevealed(
    spoiler: Any,
    isTapToReveal: Boolean,
  ) = isTapToReveal && spoiler in revealed

  fun reveal(spoiler: Any) {
    revealed += spoiler
  }

  fun bind(
    view: TextView,
    itemId: Any?,
    text: String,
    isHidden: Boolean,
    isTapToReveal: Boolean,
    viewId: Int = view.id,
    hiddenText: String? = null,
    onRevealed: () -> Unit = { view.isClickable = false },
  ) {
    val spoiler = viewId to itemId
    if (!isHidden || isRevealed(spoiler, isTapToReveal)) {
      view.text = text
      onRevealed()
      return
    }
    view.text = hiddenText ?: SPOILERS_REGEX.replace(text, SPOILERS_HIDE_SYMBOL)
    if (isTapToReveal) {
      view.onClick {
        reveal(spoiler)
        view.text = text
        onRevealed()
      }
    }
  }
}

fun View.revealedSpoilers() =
  ViewModelProvider(checkNotNull(findViewTreeViewModelStoreOwner()))[RevealedSpoilers::class.java]
