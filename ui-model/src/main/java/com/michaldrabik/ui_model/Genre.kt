package com.michaldrabik.ui_model

import androidx.annotation.StringRes

enum class Genre(
  val slug: String,
  @StringRes val displayName: Int,
  val movieId: Int?,
  val showId: Int? = movieId,
  val keyword: Int? = null,
) {
  ACTION("action", R.string.textGenreAction, 28, 10759),
  ADVENTURE("adventure", R.string.textGenreAdventure, 12, 10759),
  ANIMATION("animation", R.string.textGenreAnimation, 16),
  ANIME("anime", R.string.textGenreAnime, null, null, 210024),
  COMEDY("comedy", R.string.textGenreComedy, 35),
  CRIME("crime", R.string.textGenreCrime, 80),
  DOCUMENTARY("documentary", R.string.textGenreDocumentary, 99),
  DRAMA("drama", R.string.textGenreDrama, 18),
  FANTASY("fantasy", R.string.textGenreFantasy, 14, 10765),
  HISTORY("history", R.string.textGenreHistory, 36, null, 15126),
  HORROR("horror", R.string.textGenreHorror, 27, null, 315058),
  SF("science-fiction", R.string.textGenreScienceFiction, 878, 10765),
  ROMANCE("romance", R.string.textGenreRomance, 10749, null, 9840),
  THRILLER("thriller", R.string.textGenreThriller, 53, null, 316362),
  WAR("war", R.string.textGenreWar, 10752, 10768),
  WESTERN("western", R.string.textGenreWestern, 37),
  ;

  companion object {
    fun fromSlug(slug: String) = entries.find { it.slug.equals(slug, ignoreCase = true) }
  }
}
