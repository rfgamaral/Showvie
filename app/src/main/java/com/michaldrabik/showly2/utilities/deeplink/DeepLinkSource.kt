package com.michaldrabik.showly2.utilities.deeplink

import com.michaldrabik.common.Mode
import com.michaldrabik.ui_model.IdImdb
import com.michaldrabik.ui_model.IdTmdb

sealed class DeepLinkSource {
  data class ImdbSource(
    val id: IdImdb,
  ) : DeepLinkSource()

  data class TmdbSource(
    val id: IdTmdb,
    val type: Mode,
  ) : DeepLinkSource()

  data class MdbListSource(
    val id: String,
    val type: Mode,
  ) : DeepLinkSource()

  data class SeasonSource(
    val show: DeepLinkSource,
    val season: Int,
    val episode: Int?,
  ) : DeepLinkSource()

  val requiresAccount get() = this is MdbListSource || (this is SeasonSource && show is MdbListSource)

  companion object {
    fun parse(
      host: String?,
      path: List<String>,
    ): DeepLinkSource? {
      if (path.size < 2) return null
      val type = path[0]
      val id = path[1].substringBefore('-')
      val title = when (host?.lowercase()?.removePrefix("www.")) {
        "imdb.com", "m.imdb.com" -> if (type == "title" && path[1].matches(Regex("tt[0-9]+"))) {
          ImdbSource(IdImdb(path[1]))
        } else {
          null
        }
        "themoviedb.org" -> {
          val tmdb = id.toLongOrNull()?.takeIf { it > 0 } ?: return null
          val mode = when (type) {
            "tv" -> Mode.SHOWS
            "movie" -> Mode.MOVIES
            else -> return null
          }
          TmdbSource(IdTmdb(tmdb), mode)
        }
        "mdblist.com" -> {
          val mode = Mode.entries.find { it.type == type } ?: return null
          when {
            id.matches(Regex("tt[0-9]+")) -> ImdbSource(IdImdb(id))
            id.matches(Regex("[a-zA-Z0-9]+")) -> MdbListSource(id, mode)
            else -> null
          }
        }
        else -> null
      } ?: return null

      if (type !in listOf("show", "tv") || path.getOrNull(2) != "season") return title
      val season = path.getOrNull(3)?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
      if (path.size == 4) return SeasonSource(title, season, null)
      if (path.size != 6 || path[4] != "episode") return null
      val episode = path[5].toIntOrNull()?.takeIf { it > 0 } ?: return null
      return SeasonSource(title, season, episode)
    }
  }
}
