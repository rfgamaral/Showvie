package com.michaldrabik.ui_backup.features.import_

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.michaldrabik.ui_backup.R
import com.michaldrabik.ui_backup.features.export.cases.CreateBackupSchemeFromJsonUseCase
import com.michaldrabik.ui_backup.features.import_.model.BackupImportStatus.Idle
import com.michaldrabik.ui_backup.features.import_.model.BackupImportStatus.Initializing
import com.michaldrabik.ui_backup.features.import_.workers.BackupImportWorker
import com.michaldrabik.ui_backup.model.BackupScheme
import com.michaldrabik.ui_base.Logger
import com.michaldrabik.ui_base.utilities.extensions.SUBSCRIBE_STOP_TIMEOUT
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
class BackupImportViewModel @Inject constructor(
  private val backupImportWorker: BackupImportWorker,
  private val parseBackup: CreateBackupSchemeFromJsonUseCase,
) : ViewModel() {

  private val initialState = BackupImportUiState()

  private val importingState = MutableStateFlow(initialState.isImporting)
  private val successState = MutableStateFlow(initialState.isSuccess)
  private val errorState = MutableStateFlow(initialState.error)

  init {
    backupImportWorker.statusListener = { status ->
      importingState.update { status }
      Timber.d("Importing state: $status")
    }
  }

  fun runImport(jsonInput: String) {
    if (importingState.value != Idle) return
    viewModelScope.launch {
      try {
        importingState.update { Initializing }
        delay(1.seconds)
        val importScheme = createImportData(jsonInput)
        if (importScheme != null) {
          backupImportWorker.run(importScheme)
          successState.update { true }
        }
      } catch (error: Throwable) {
        rethrowCancellation(error) {
          errorState.update { R.string.errorBackupImport }
          Timber.e(error)
        }
      } finally {
        importingState.update { Idle }
      }
    }
  }

  private fun createImportData(jsonInput: String): BackupScheme? {
    try {
      return parseBackup(jsonInput).getOrThrow()
    } catch (error: Throwable) {
      rethrowCancellation(error) {
        errorState.update { R.string.errorBackupInvalid }
        Logger.record(error, "BackupImportViewModel::createImportData()")
      }
      return null
    }
  }

  fun clearState() {
    importingState.update { Idle }
    successState.update { false }
    errorState.update { null }
  }

  val uiState = combine(
    importingState,
    successState,
    errorState,
  ) { s1, s2, s3 ->
    BackupImportUiState(
      isImporting = s1,
      isSuccess = s2,
      error = s3,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(SUBSCRIBE_STOP_TIMEOUT),
    initialValue = BackupImportUiState(),
  )
}
