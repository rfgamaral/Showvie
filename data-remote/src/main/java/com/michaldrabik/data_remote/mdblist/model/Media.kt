package com.michaldrabik.data_remote.mdblist.model

data class Media(
  val ids: Ids,
  val score: Float?,
  val ratings: List<Source> = emptyList(),
) {
  data class Ids(
    val tmdb: Long,
    val mdblist: String?,
  )

  data class Source(
    val source: String,
    val value: Float?,
  )
}
