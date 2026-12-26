package com.michaldrabik.ui_backup.features.showly

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
internal class ShowlyImportViewModel @Inject constructor(
  private val reader: ShowlyBackupReader,
  private val importer: ShowlyImportCase,
  private val dispatchers: CoroutineDispatchers,
) : ViewModel() {

  sealed interface State {
    data object Idle : State

    data object Reading : State

    data object Invalid : State

    data class Review(
      val plan: ShowlyImportPlan,
      val retry: Boolean = false,
    ) : State

    data class Importing(
      val done: Int,
      val total: Int,
    ) : State

    data class Complete(
      val plan: ShowlyImportPlan,
    ) : State
  }

  private val state = MutableStateFlow<State>(State.Idle)
  val uiState = state.asStateFlow()

  fun read(uri: Uri) {
    if (state.value != State.Idle && state.value != State.Invalid) return
    state.value = State.Reading
    viewModelScope.launch {
      state.value = try {
        State.Review(withContext(dispatchers.IO) { importer.preview(reader.read(uri)) })
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        State.Invalid
      }
    }
  }

  fun confirm() {
    val plan = (state.value as? State.Review)?.plan ?: return
    if (plan.count == 0) return
    state.value = State.Importing(0, 0)
    viewModelScope.launch {
      state.value = try {
        val result = withContext(dispatchers.IO) {
          importer.apply(plan) { done, total -> state.value = State.Importing(done, total) }
        }
        State.Complete(result)
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        State.Review(plan, retry = true)
      }
    }
  }
}
