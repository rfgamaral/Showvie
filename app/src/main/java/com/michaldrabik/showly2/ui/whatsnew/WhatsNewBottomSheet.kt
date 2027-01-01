package com.michaldrabik.showly2.ui.whatsnew

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.text.style.LeadingMarginSpan
import android.text.style.TabStopSpan
import android.text.style.URLSpan
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.core.os.bundleOf
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import androidx.core.text.getSpans
import androidx.core.text.inSpans
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.ViewWhatsNewSheetBinding
import com.michaldrabik.ui_base.BaseBottomSheetFragment
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@AndroidEntryPoint
class WhatsNewBottomSheet : BaseBottomSheetFragment(R.layout.view_whats_new_sheet) {

  companion object {
    const val TAG = "WhatsNewBottomSheet"

    private const val ARG_LAST_SEEN_VERSION = "ARG_LAST_SEEN_VERSION"
    private const val HEADING = "### "
    private const val BULLET = "- "
    private val BOLD_OR_LINK = Regex("""\*\*(.+?)\*\*|\[(.+?)\]\((.+?)\)""")

    fun create(lastSeenVersion: Int) =
      WhatsNewBottomSheet().apply {
        arguments = bundleOf(ARG_LAST_SEEN_VERSION to lastSeenVersion)
      }

    fun createForDeveloper() = WhatsNewBottomSheet()
  }

  @Inject lateinit var changelog: Changelog

  private val binding by viewBinding(ViewWhatsNewSheetBinding::bind)

  override fun getTheme(): Int = R.style.CustomBottomSheetDialog

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    binding.viewWhatsNewButton.onClick { dismiss() }

    val dateFormat = DateTimeFormatter
      .ofLocalizedDate(FormatStyle.LONG)
      .withLocale(resources.configuration.locales[0])
    val lastSeenVersion = arguments?.getInt(ARG_LAST_SEEN_VERSION)
    if (lastSeenVersion == null) addUnreleased()
    val releases = lastSeenVersion?.let { changelog.loadNewerThan(it) } ?: changelog.loadLatest()
    releases.forEach { release ->
      addText(R.layout.view_whats_new_version, "${release.versionName} · ${dateFormat.format(release.date)}")
      release.notes.forEach(::addNote)
    }
  }

  override fun setupHeight(
    behavior: BottomSheetBehavior<*>,
    screenHeight: Int,
  ) {
    behavior.maxHeight = (screenHeight * 0.9).toInt()
  }

  private fun addUnreleased() {
    val notes = changelog.loadUnreleased()
    if (notes.isEmpty()) return
    addText(R.layout.view_whats_new_version, getString(R.string.textWhatsNewUnreleased))
    notes.forEach(::addNote)
  }

  private fun addNote(note: String) {
    if (note.startsWith(HEADING)) {
      addText(R.layout.view_whats_new_heading, note.removePrefix(HEADING))
      return
    }
    val text = formatInline(note.removePrefix(BULLET))
    val view = addText(R.layout.view_whats_new_note, if (note.startsWith(BULLET)) formatBullet(text) else text)
    if (text.getSpans<URLSpan>().isNotEmpty()) view.movementMethod = LinkMovementMethod.getInstance()
  }

  private fun formatBullet(text: CharSequence): CharSequence {
    val indent = requireContext().dimenToPx(R.dimen.spaceNormal)
    return buildSpannedString {
      inSpans(TabStopSpan.Standard(indent), LeadingMarginSpan.Standard(0, indent)) {
        append("•\t")
        append(text)
      }
    }
  }

  private fun formatInline(text: String) =
    buildSpannedString {
      var end = 0
      BOLD_OR_LINK.findAll(text).forEach { match ->
        val (boldText, linkText, url) = match.destructured
        append(text, end, match.range.first)
        if (boldText.isNotEmpty()) {
          bold { append(boldText) }
        } else {
          inSpans(URLSpan(url)) { append(linkText) }
        }
        end = match.range.last + 1
      }
      append(text, end, text.length)
    }

  private fun addText(
    @LayoutRes layoutResId: Int,
    text: CharSequence,
  ): TextView {
    val container = binding.viewWhatsNewNotes
    val view = LayoutInflater.from(container.context).inflate(layoutResId, container, false) as TextView
    view.text = text
    container.addView(view)
    return view
  }
}
