package com.michaldrabik.ui_base.common.sheets.ratings

import android.content.Context
import com.michaldrabik.repository.RatingPromptsRepository
import com.michaldrabik.ui_base.common.AppScopeProvider
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.RatingPrompt
import com.michaldrabik.ui_model.RatingType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickRatings @Inject constructor(
  @ApplicationContext private val context: Context,
  private val prompts: RatingPromptsRepository,
) {

  private val pendingState = MutableStateFlow(emptyList<RatingPrompt>())
  val pending = pendingState.asStateFlow()

  fun ask(
    type: RatingType,
    ids: List<IdTmdb>,
  ) {
    (context as AppScopeProvider).appScope.launch {
      val items = prompts.loadQuickRatings(type, ids.map { it.id })
      pendingState.update { (it + items).distinctBy { item -> item.type to item.id } }
    }
  }

  fun takePending() = pendingState.getAndUpdate { emptyList() }
}
