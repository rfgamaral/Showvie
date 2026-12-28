package com.michaldrabik.showly2.ui.onboarding

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.Space
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.appcompat.widget.AppCompatRadioButton
import androidx.core.view.ViewCompat
import androidx.core.view.isInvisible
import androidx.core.view.isNotEmpty
import androidx.core.view.setPadding
import androidx.core.view.updateLayoutParams
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.michaldrabik.common.Mode
import com.michaldrabik.common.TrackingMode
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.ViewOnboardingLabelBinding
import com.michaldrabik.showly2.ui.onboarding.OnboardingViewModel.Spoiler
import com.michaldrabik.showly2.ui.onboarding.OnboardingViewModel.Step
import com.michaldrabik.ui_base.utilities.extensions.getLocaleStringResource
import com.michaldrabik.ui_model.RatingType
import com.michaldrabik.ui_settings.sections.tracking.label
import com.michaldrabik.ui_settings.sections.tracking.ratingTypes
import java.util.Locale
import kotlin.math.roundToInt

internal class OnboardingContent(
  private val root: LinearLayout,
  private val model: OnboardingViewModel,
) {
  private val context = root.context
  private val compact = context.resources.configuration.screenHeightDp < 740
  private val Int.dp get() = (this * context.resources.displayMetrics.density).roundToInt()
  private val largeArtHeight = if (compact) 134 else 168
  private val largeArtSize = minOf(largeArtHeight.dp, (context.resources.configuration.screenWidthDp - 44).dp / 2)
  private val ink = context.getColor(R.color.onboardingInk)
  private val normal = context.getColor(R.color.colorTextPrimary)
  private val secondary = context.getColor(R.color.colorTextSecondary)
  private val compactPanels = compact || (model.step == Step.SPOILERS && model.tracking.both)
  private val gap = if (compactPanels) 12.dp else 20.dp

  fun render() {
    root.removeAllViews()
    when (model.step) {
      Step.WELCOME -> welcome()
      Step.TRACKING -> tracking()
      Step.RATINGS -> ratings()
      Step.SPOILERS -> spoilers()
      Step.MDBLIST -> mdbList()
    }
  }

  private fun welcome() {
    val locale = Locale.forLanguageTag(model.language.code)
    val frame = artwork(R.drawable.onboarding_frames, largeArtHeight)
    val logo = ImageView(context).apply { setImageResource(R.mipmap.ic_launcher_round) }
    val size = largeArtSize * 7 / 10
    frame.addView(logo, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
    root.label(context.getLocaleStringResource(locale, R.string.textDisclaimerTitle), 29, bold = true, top = 24.dp)
    root.label(context.getString(R.string.onboardingIntro), 17, color = secondary, top = 14.dp)
    val notice = context.getLocaleStringResource(locale, R.string.textDisclaimerText)
    root.label(notice, 17, bold = true, top = 28.dp).apply {
      background = rounded(R.color.onboardingWarning, 26).apply {
        val width = context.resources.getDimensionPixelSize(R.dimen.onboardingWarningStroke)
        setStroke(width, context.getColor(R.color.onboardingWarningOutline))
      }
      setPadding(18.dp, 26.dp, 18.dp, 26.dp)
    }
  }

  private fun mdbList() {
    val frame = artwork(null, largeArtHeight)
    val scale = largeArtSize / 130F
    val size = (64 * scale).roundToInt()
    val offset = (56 * scale).roundToInt()
    for ((icon, x) in listOf(R.drawable.ic_mdblist to -offset, R.drawable.ic_showly to offset)) {
      val logo = ShapeableImageView(context).apply {
        setImageResource(icon)
        shapeAppearanceModel = shapeAppearanceModel.withCornerSize(size / 2F)
        translationX = x.toFloat()
      }
      frame.addView(logo, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
    }
    val sync = ImageView(context).apply {
      setImageResource(R.drawable.ic_sync)
      setColorFilter(ink)
    }
    val arrowSize = (38 * scale).roundToInt()
    frame.addView(sync, FrameLayout.LayoutParams(arrowSize, arrowSize, Gravity.CENTER))
    val titleSize = (context.resources.configuration.screenWidthDp * 0.07F).roundToInt().coerceIn(23, 29)
    val title = root.label(context.getString(R.string.textSettingsMdbListAuthorizeTitle), titleSize, true, top = 24.dp)
    ViewCompat.setAccessibilityHeading(title, true)
    root.label(context.getString(R.string.onboardingMdbListHint), 17, color = secondary, top = 14.dp)
  }

  private fun heading(
    @DrawableRes image: Int,
    @StringRes title: Int,
    @StringRes hint: Int,
  ) {
    artwork(image, if (compact) 58 else 78)
    val heading = root.label(context.getString(title), if (compact) 24 else 26, bold = true, top = 8.dp)
    ViewCompat.setAccessibilityHeading(heading, true)
    root.label(context.getString(hint), 15, color = secondary, top = 6.dp)
  }

  private fun artwork(
    @DrawableRes image: Int?,
    height: Int,
  ): FrameLayout {
    val frame = FrameLayout(context)
    root.addView(frame, MATCH_PARENT, height.dp)
    val sparks = if (height == largeArtHeight) R.drawable.onboarding_welcome_sparks else R.drawable.onboarding_sparks
    for (layer in listOfNotNull(R.drawable.onboarding_orbit, sparks, image)) {
      frame.addView(ImageView(context).apply { setImageResource(layer) }, MATCH_PARENT, MATCH_PARENT)
    }
    return frame
  }

  private fun tracking() {
    heading(R.drawable.onboarding_tracking, R.string.textSettingsTracking, R.string.onboardingTrackingHint)
    val options = addPanel()
    options.panelHeading(R.string.textSettingsTrackingMode, R.string.onboardingTrackingModeHint)
    val both = mediaCard(model.both, R.drawable.onboarding_both, R.string.textTrackBoth)
    options.addView(both, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = 10.dp })
    options.row(10.dp).apply {
      addView(mediaCard(TrackingMode.SHOWS_ONLY, R.drawable.onboarding_show, R.string.textTrackShowsOnly), half())
      addView(Space(context), 10.dp, 1)
      addView(mediaCard(TrackingMode.MOVIES_ONLY, R.drawable.onboarding_movie, R.string.textTrackMoviesOnly), half())
    }
    addPanel().apply {
      isInvisible = !model.tracking.both
      panelHeading(R.string.onboardingDisplayOrder, R.string.onboardingDisplayOrderHint)
      row(10.dp).apply {
        orderButton(TrackingMode.SHOWS_FIRST, R.string.textShows)
        addView(Space(context), 10.dp, 1)
        orderButton(TrackingMode.MOVIES_FIRST, R.string.textMovies)
      }
    }
  }

  private fun mediaCard(
    mode: TrackingMode,
    @DrawableRes image: Int,
    @StringRes title: Int,
  ): LinearLayout {
    val checked = model.tracking == mode
    val card = LinearLayout(context).apply {
      isSelected = checked
      background = choice(checked)
      minimumHeight = if (mode.both) 66.dp else 96.dp
      isFocusable = true
      setOnClickListener { select(mode) }
      orientation = if (mode.both) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
      gravity = Gravity.CENTER
      setPadding(if (mode.both) 24.dp else 8.dp, 12.dp, if (mode.both) 24.dp else 8.dp, 12.dp)
    }
    val icon = ImageView(context).apply {
      setImageResource(image)
      setColorFilter(if (checked) ink else secondary)
    }
    card.addView(icon, 28.dp, 28.dp)
    val label = card.label(context.getString(title), 16, bold = true, color = if (checked) ink else normal)
    label.layoutParams = LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
      if (mode.both) marginStart = 10.dp else topMargin = 10.dp
    }
    return card
  }

  private fun LinearLayout.orderButton(
    mode: TrackingMode,
    @StringRes title: Int,
  ) {
    val button = AppCompatRadioButton(context).apply {
      setupChoice(title, model.tracking == mode)
      setOnClickListener { select(mode) }
    }
    addView(button, half())
  }

  private fun select(mode: TrackingMode) {
    if (model.tracking == mode) return
    model.tracking = mode
    render()
  }

  private fun ratings() {
    heading(R.drawable.onboarding_ratings, R.string.onboardingRatings, R.string.onboardingRatingsHint)
    ratingSection(true, R.string.textSettingsQuickRatingsTitle, R.string.onboardingQuickHint)
    ratingSection(false, R.string.textSettingsRatingRemindersTitle, R.string.onboardingReminderHint)
  }

  private fun ratingSection(
    quick: Boolean,
    @StringRes title: Int,
    @StringRes hint: Int,
  ) {
    val panel = addPanel()
    if (model.tracking == TrackingMode.MOVIES_ONLY) {
      val toggle = panel.toggle(title, model.isRated(RatingType.MOVIE, quick)) {
        model.toggleRating(RatingType.MOVIE, quick)
      }
      val icon = if (quick) R.drawable.ic_star_small else R.drawable.ic_notification_bell
      val drawable = AppCompatResources.getDrawable(context, icon)?.mutate()
      drawable?.setBounds(0, 0, 21.dp, 21.dp)
      drawable?.setTint(ink)
      toggle.setCompoundDrawablesRelative(drawable, null, null, null)
      toggle.compoundDrawablePadding = 8.dp
      panel.label(context.getString(hint), 14, color = secondary).gravity = Gravity.START
      return
    }

    panel.panelHeading(title, hint)
    for (pair in model.tracking.ratingTypes.chunked(2)) {
      val row = panel.row(10.dp)
      if (pair.size == 1) row.addView(Space(context), LayoutParams(0, 1, 0.5F))
      pair.forEachIndexed { index, type ->
        if (index > 0) row.addView(Space(context), 10.dp, 1)
        val box = checkChoice(title, type.label, model.isRated(type, quick)) {
          model.toggleRating(type, quick)
        }
        row.addView(box, half())
      }
      if (pair.size == 1) row.addView(Space(context), LayoutParams(0, 1, 0.5F))
    }
  }

  private fun spoilers() {
    heading(R.drawable.onboarding_spoilers, R.string.textSettingsSpoilers, R.string.onboardingSpoilersHint)
    val off = AppCompatRadioButton(context)
    val on = AppCompatRadioButton(context)

    fun updateReveal() {
      val enabled = model.canReveal
      on.isChecked = enabled && model.tapToReveal
      off.isChecked = !on.isChecked
      for (button in listOf(off, on)) {
        button.isEnabled = enabled
        button.alpha = if (enabled) 1F else 0.6F
        button.updateChoice()
      }
    }

    val both = model.tracking.both
    val panels = if (both) root.row(gap) else root
    for (mode in model.tracking.tabs) {
      val show = mode == Mode.SHOWS
      val title = if (show) R.string.textShows else R.string.textMovies
      val hint = if (show) R.string.onboardingShowsHint else R.string.onboardingMoviesHint
      val section = if (both) {
        if (panels.isNotEmpty()) panels.addView(Space(context), 10.dp, 1)
        panel().also { panels.addView(it, half()) }
      } else {
        addPanel()
      }
      section.panelHeading(title, hint)
      section.spoilerOptions(
        title,
        R.string.onboardingDescriptions to if (show) Spoiler.SHOW_DESCRIPTION else Spoiler.MOVIE_DESCRIPTION,
        R.string.onboardingRatings to if (show) Spoiler.SHOW_RATING else Spoiler.MOVIE_RATING,
        stacked = both,
        onChange = ::updateReveal,
      )
    }

    if (Mode.SHOWS in model.tracking.tabs) {
      addPanel().apply {
        val title = R.string.textSettingsSpoilersEpisodes
        panelHeading(title, R.string.onboardingEpisodesHint)
        spoilerOptions(
          title,
          R.string.onboardingTitles to Spoiler.EPISODE_TITLE,
          R.string.onboardingImages to Spoiler.EPISODE_IMAGE,
          onChange = ::updateReveal,
        )
        spoilerOptions(
          title,
          R.string.onboardingDescriptions to Spoiler.EPISODE_DESCRIPTION,
          R.string.onboardingRatings to Spoiler.EPISODE_RATING,
          onChange = ::updateReveal,
        )
      }
    }

    addPanel().apply {
      panelHeading(R.string.onboardingTap, R.string.onboardingTapHint)
      row(10.dp).apply {
        off.setupChoice(R.string.onboardingOff, !model.tapToReveal)
        on.setupChoice(R.string.onboardingOn, model.tapToReveal)
        addView(off, half())
        addView(Space(context), 10.dp, 1)
        addView(on, half())
      }
    }
    for (button in listOf(off, on)) {
      button.contentDescription = context.getString(R.string.onboardingTap) + ", " + button.text
      button.setOnClickListener {
        model.tapToReveal = button == on
        updateReveal()
      }
    }
    updateReveal()
  }

  private fun LinearLayout.spoilerOptions(
    @StringRes title: Int,
    first: Pair<Int, Spoiler>,
    second: Pair<Int, Spoiler>,
    stacked: Boolean = false,
    onChange: () -> Unit,
  ) {
    val row = if (stacked) null else row(10.dp)
    for ((label, field) in listOf(first, second)) {
      val box = checkChoice(title, label, model.isHidden(field)) {
        model.setHidden(field, it)
        onChange()
      }
      if (row == null) {
        addView(box, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = 10.dp })
      } else {
        if (row.isNotEmpty()) row.addView(Space(context), 10.dp, 1)
        row.addView(box, half())
      }
    }
  }

  private fun checkChoice(
    @StringRes title: Int,
    @StringRes label: Int,
    selected: Boolean,
    onChange: (Boolean) -> Unit,
  ) = AppCompatCheckBox(context).apply {
    setupChoice(label, selected)
    contentDescription = context.getString(title) + ", " + text
    setOnCheckedChangeListener { _, checked ->
      onChange(checked)
      updateChoice()
    }
  }

  private fun LinearLayout.toggle(
    @StringRes title: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
  ): SwitchMaterial {
    val toggle = SwitchMaterial(context).apply {
      setText(title)
      textSize = 16F
      minHeight = 48.dp
      setPadding(8.dp, 4.dp, 8.dp, 4.dp)
      switchPadding = 8.dp
      isChecked = checked
      setTextColor(if (checked) ink else normal)
      setOnCheckedChangeListener { _, enabled ->
        setTextColor(if (enabled) ink else normal)
        onChange(enabled)
      }
    }
    addView(toggle, MATCH_PARENT, WRAP_CONTENT)
    return toggle
  }

  private fun LinearLayout.label(
    value: String,
    size: Int,
    bold: Boolean = false,
    color: Int = normal,
    top: Int = 0,
  ): TextView {
    val label = ViewOnboardingLabelBinding.inflate(LayoutInflater.from(context), this, true).root
    return label.apply {
      text = value
      textSize = size.toFloat()
      setTextColor(color)
      if (bold) setTypeface(typeface, Typeface.BOLD)
      updateLayoutParams<LayoutParams> { topMargin = top }
    }
  }

  private fun addPanel() =
    panel().also {
      root.addView(it, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = gap })
    }

  private fun panel() =
    LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(if (compactPanels) 12.dp else 16.dp)
      background = rounded(R.color.colorPrimary, 24)
    }

  private fun LinearLayout.panelHeading(
    @StringRes title: Int,
    @StringRes hint: Int,
  ) {
    label(context.getString(title), 18, bold = true).includeFontPadding = !compactPanels
    val spacing = if (compactPanels) 4.dp else 5.dp
    label(context.getString(hint), 14, color = secondary, top = spacing).includeFontPadding = !compactPanels
  }

  private fun LinearLayout.row(top: Int): LinearLayout {
    val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    addView(row, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = top })
    return row
  }

  private fun half() = LayoutParams(0, WRAP_CONTENT, 1F)

  private fun rounded(
    @ColorRes color: Int,
    radius: Int,
  ) = GradientDrawable().apply {
    cornerRadius = radius.dp.toFloat()
    setColor(context.getColor(color))
  }

  private fun CompoundButton.setupChoice(
    @StringRes title: Int,
    checked: Boolean,
  ) {
    setText(title)
    buttonDrawable = null
    gravity = Gravity.CENTER
    textSize = 14F
    minimumHeight = 48.dp
    setPadding(4.dp, 6.dp, 4.dp, 6.dp)
    isChecked = checked
    updateChoice()
  }

  private fun CompoundButton.updateChoice() {
    setTextColor(if (isChecked) ink else normal)
    background = choice(isChecked)
  }

  private fun choice(selected: Boolean): GradientDrawable {
    val fill = if (selected) R.color.onboardingSoft else R.color.colorBackground
    val outline = if (selected) R.color.colorAccent else R.color.onboardingLine
    return rounded(fill, 18).apply { setStroke(1.dp, context.getColor(outline)) }
  }
}
