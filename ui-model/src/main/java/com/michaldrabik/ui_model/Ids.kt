package com.michaldrabik.ui_model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Ids(
  val tmdb: IdTmdb,
  val tvdb: IdTvdb,
  val imdb: IdImdb,
) : Parcelable {

  companion object {
    val EMPTY = Ids(
      IdTmdb(),
      IdTvdb(),
      IdImdb(),
    )
  }
}

sealed interface Id : Parcelable

@JvmInline
@Parcelize
value class IdTvdb(
  val id: Long = -1,
) : Id

@JvmInline
@Parcelize
value class IdImdb(
  val id: String = "",
) : Id

@JvmInline
@Parcelize
value class IdTmdb(
  val id: Long = -1,
) : Id
