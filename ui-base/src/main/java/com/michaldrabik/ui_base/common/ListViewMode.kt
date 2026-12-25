package com.michaldrabik.ui_base.common

import android.content.Context
import com.google.android.material.chip.Chip
import com.michaldrabik.ui_base.R
import com.michaldrabik.ui_base.utilities.extensions.onClick
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.reflect.KMutableProperty0

enum class ListViewMode(
  val icon: Int,
  val label: Int,
) {
  LIST_NORMAL(R.drawable.ic_view_list, R.string.layoutDetailedList),
  LIST_COMPACT(R.drawable.ic_view_compact, R.string.layoutCompactList),
  GRID_TITLES(R.drawable.ic_view_grid_titles, R.string.layoutTitledGrid),
  GRID_POSTERS(R.drawable.ic_view_grid, R.string.layoutPosterGrid),
  ;

  val isGrid get() = this == GRID_TITLES || this == GRID_POSTERS
  val next get() = entries[(ordinal + 1) % entries.size]

  fun description(context: Context) =
    context.getString(R.string.layoutSwitch, context.getString(label), context.getString(next.label))

  fun bind(
    chip: Chip,
    changeLayout: () -> Unit,
  ) {
    chip.setChipIconResource(icon)
    chip.contentDescription = description(chip.context)
    chip.onClick(safe = false) { changeLayout() }
  }
}

class CollectionLayout(
  private val preference: KMutableProperty0<String>,
) {
  private val current = MutableStateFlow(loadMode())
  val mode = current.asStateFlow()

  private fun loadMode(): ListViewMode {
    val saved = preference.get()
    return ListViewMode.entries.firstOrNull { it.name == saved } ?: ListViewMode.LIST_NORMAL
  }

  fun cycle() {
    val next = mode.value.next
    preference.set(next.name)
    current.value = next
  }
}
