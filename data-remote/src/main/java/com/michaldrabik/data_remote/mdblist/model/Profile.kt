package com.michaldrabik.data_remote.mdblist.model

data class Profile(
  val user: User,
  val background: Background?,
) {
  data class User(
    val username: String,
    val followers_count: Int?,
    val following_count: Int?,
    val date_joined: String?,
  )

  data class Background(
    val mode: String?,
    val url: String?,
  )
}
