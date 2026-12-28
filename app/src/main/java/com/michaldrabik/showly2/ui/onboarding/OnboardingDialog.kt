package com.michaldrabik.showly2.ui.onboarding

import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import com.google.android.material.snackbar.Snackbar
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.showly2.R
import com.michaldrabik.showly2.databinding.DialogOnboardingBinding
import com.michaldrabik.showly2.ui.onboarding.OnboardingViewModel.Save
import com.michaldrabik.showly2.ui.onboarding.OnboardingViewModel.Step
import com.michaldrabik.ui_base.utilities.extensions.getLocaleStringResource
import com.michaldrabik.ui_base.utilities.extensions.launchAndRepeatStarted
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openMdbListSignIn
import com.michaldrabik.ui_base.utilities.extensions.showErrorSnackbar
import com.michaldrabik.ui_base.utilities.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class OnboardingDialog : DialogFragment(R.layout.dialog_onboarding) {

  companion object {
    const val TAG = "onboarding"
    const val INITIAL = "initial"
    const val COMPLETE = "onboardingComplete"
  }

  @Inject lateinit var session: MdbListSession

  private val viewModel by viewModels<OnboardingViewModel>()
  private val binding by viewBinding(DialogOnboardingBinding::bind)
  private val initial get() = requireArguments().getBoolean(INITIAL)
  private val lastStep by lazy {
    if (session.isConfigured && !session.isAuthorized()) Step.MDBLIST else Step.SPOILERS
  }

  override fun onCreateDialog(savedInstanceState: Bundle?): AppCompatDialog {
    isCancelable = false
    return AppCompatDialog(requireContext(), R.style.AppTheme).apply {
      onBackPressedDispatcher.addCallback(this) { back() }
      window?.let {
        WindowCompat.setDecorFitsSystemWindows(it, false)
        val mode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val light = mode == Configuration.UI_MODE_NIGHT_NO
        WindowCompat.getInsetsController(it, it.decorView).apply {
          isAppearanceLightStatusBars = light
          isAppearanceLightNavigationBars = light
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    requireDialog().window?.setLayout(MATCH_PARENT, MATCH_PARENT)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (view != null) render()
  }

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
      val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
      root.setPadding(bars.left, bars.top, bars.right, bars.bottom)
      insets
    }
    binding.back.onClick { back() }
    binding.skip.onClick { viewModel.save(initial) }
    binding.next.onClick {
      when {
        viewModel.step < lastStep -> move(1)
        viewModel.step == Step.MDBLIST && !session.isAuthorized() -> connect()
        else -> viewModel.save(initial)
      }
    }
    if (viewModel.step == Step.MDBLIST && session.isAuthorized()) viewModel.save(initial)
    render()
    launchAndRepeatStarted(
      { viewModel.saveState.collect { onSaveState(it) } },
    )
  }

  private fun connect() {
    openMdbListSignIn(session) { error ->
      val message = if (error.textResId == R.string.errorMdbListAuthorization) {
        R.string.onboardingMdbListError
      } else {
        error.textResId
      }
      showError(message)
    }
  }

  private fun showError(
    @StringRes message: Int,
  ) {
    binding.root
      .showErrorSnackbar(getString(message))
      .setAnchorView(binding.next)
      .setDuration(Snackbar.LENGTH_LONG)
  }

  private fun back() {
    if (binding.saving.isVisible) return
    when {
      viewModel.step != Step.WELCOME -> move(-1)
      initial -> requireActivity().finish()
      else -> dismiss()
    }
  }

  private fun move(delta: Int) {
    viewModel.step = Step.entries[viewModel.step.ordinal + delta]
    render()
    binding.scroll.scrollTo(0, 0)
  }

  private fun render() {
    val step = viewModel.step
    val welcome = step == Step.WELCOME
    val centered = welcome || step == Step.MDBLIST
    val context = requireContext()
    with(binding) {
      header.isVisible = !welcome
      scroll.isFillViewport = centered
      skip.isVisible = step < lastStep || step == Step.MDBLIST
      steps.removeAllViews()
      steps.contentDescription = getString(R.string.onboardingStep, step.ordinal, lastStep.ordinal)
      val size = (7 * resources.displayMetrics.density).toInt()
      for (index in 1..lastStep.ordinal) {
        val active = step.ordinal == index
        val dot = View(context)
        dot.background = GradientDrawable().apply {
          cornerRadius = size.toFloat()
          setColor(context.getColor(if (active) R.color.colorAccent else R.color.onboardingLine))
        }
        val params = LinearLayout.LayoutParams(if (active) size * 3 else size, size)
        params.marginStart = size / 2
        params.marginEnd = size / 2
        steps.addView(dot, params)
      }
      val locale = Locale.forLanguageTag(viewModel.language.code)
      next.text = when (step) {
        Step.WELCOME -> context.getLocaleStringResource(locale, R.string.textDisclaimerConfirmText)
        Step.SPOILERS -> getString(if (step == lastStep) R.string.onboardingDone else R.string.onboardingContinue)
        Step.MDBLIST -> getString(R.string.textSettingsMdbListAuthorizeTitle)
        else -> getString(R.string.onboardingContinue)
      }
      val top = context.getColor(R.color.onboardingTop)
      val bottom = context.getColor(R.color.colorBackground)
      val colors = if (centered) intArrayOf(top, bottom, bottom) else intArrayOf(top, bottom, bottom, bottom, bottom)
      requireDialog().window?.setBackgroundDrawable(GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors))
      OnboardingContent(content, viewModel).render()
    }
  }

  fun onMdbListState(
    loading: Boolean,
    connected: Boolean?,
  ) {
    if (view == null || viewModel.step != Step.MDBLIST) return
    if (connected == true) {
      viewModel.save(initial)
      return
    }
    if (viewModel.saveState.value == Save.SAVING || viewModel.saveState.value == Save.DONE) return
    setBusy(loading)
    if (connected == false) showError(R.string.onboardingMdbListError)
  }

  private fun setBusy(busy: Boolean) {
    with(binding) {
      next.isEnabled = !busy
      skip.isEnabled = !busy
      back.isEnabled = !busy
      saving.isVisible = busy
    }
  }

  private fun onSaveState(state: Save) {
    when (state) {
      Save.IDLE -> Unit
      Save.SAVING -> setBusy(true)
      Save.DONE -> {
        parentFragmentManager.setFragmentResult(COMPLETE, requireArguments())
        dismiss()
      }
      Save.ERROR -> {
        setBusy(false)
        showError(R.string.onboardingSaveError)
      }
    }
  }
}
