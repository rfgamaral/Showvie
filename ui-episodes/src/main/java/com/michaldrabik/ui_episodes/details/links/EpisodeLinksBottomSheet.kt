package com.michaldrabik.ui_episodes.details.links

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import android.view.View
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import com.michaldrabik.data_remote.tmdb.TmdbRemoteDataSource
import com.michaldrabik.ui_base.BaseBottomSheetFragment
import com.michaldrabik.ui_base.utilities.extensions.onClick
import com.michaldrabik.ui_base.utilities.extensions.openWebUrl
import com.michaldrabik.ui_base.utilities.extensions.requireParcelable
import com.michaldrabik.ui_base.utilities.extensions.visibleIf
import com.michaldrabik.ui_base.utilities.viewBinding
import com.michaldrabik.ui_episodes.R
import com.michaldrabik.ui_episodes.databinding.ViewEpisodeLinksBinding
import com.michaldrabik.ui_model.Episode
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_navigation.java.NavigationArgs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import javax.inject.Inject

@AndroidEntryPoint
class EpisodeLinksBottomSheet : BaseBottomSheetFragment(R.layout.view_episode_links) {

  @Parcelize
  data class Options(
    val showIds: Ids,
    val title: String,
    val season: Int,
    val episodeNumber: Int,
  ) : Parcelable

  companion object {
    fun createBundle(
      showIds: Ids,
      episode: Episode,
    ): Bundle {
      val options = Options(
        showIds = showIds,
        title = episode.title,
        season = episode.season,
        episodeNumber = episode.number,
      )
      return bundleOf(NavigationArgs.ARG_OPTIONS to options)
    }
  }

  @Inject lateinit var tmdb: TmdbRemoteDataSource

  private val binding by viewBinding(ViewEpisodeLinksBinding::bind)

  private val options by lazy { requireParcelable<Options>(NavigationArgs.ARG_OPTIONS) }
  private val showIds by lazy { options.showIds }
  private val season by lazy { options.season }
  private val episodeNumber by lazy { options.episodeNumber }

  override fun getTheme(): Int = R.style.CustomBottomSheetDialog

  override fun onViewCreated(
    view: View,
    savedInstanceState: Bundle?,
  ) {
    super.onViewCreated(view, savedInstanceState)
    setupView()
  }

  private fun setupView() {
    with(binding) {
      val searchQuery = android.net.Uri.encode(
        "${options.title} ${showIds.imdb.id} season $season episode $episodeNumber",
      )
      viewEpisodeLinksGoogle.onClick {
        openWebUrl("https://www.google.com/search?q=$searchQuery")
      }

      viewEpisodeLinksDuckDuck.onClick {
        openWebUrl("https://duckduckgo.com/?q=$searchQuery")
      }

      viewEpisodeLinksButtonClose.onClick {
        closeSheet()
      }
    }

    binding.viewEpisodeLinksMdbList.run {
      visibleIf(showIds.imdb.id.isNotBlank())
      onClick { openWebUrl("https://mdblist.com/show/${showIds.imdb.id}/season/$season/episode/$episodeNumber") }
    }
    binding.viewEpisodeLinksTmdb.onClick {
      openWebUrl("https://www.themoviedb.org/tv/${showIds.tmdb.id}/season/$season/episode/$episodeNumber")
    }

    setExternalLinks(null, null)
    viewLifecycleOwner.lifecycleScope.launch {
      val ids = try {
        tmdb.fetchEpisodeIds(showIds.tmdb.id, season, episodeNumber)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        return@launch
      }
      setExternalLinks(ids.imdb_id, ids.tvdb_id)
    }
  }

  private fun setExternalLinks(
    imdb: String?,
    tvdb: Long?,
  ) {
    binding.viewEpisodeLinksTvdb.run {
      isEnabled = tvdb != null && tvdb > 0 && showIds.tvdb.id > 0
      alpha = if (isEnabled) 1F else 0.5F
      if (isEnabled) onClick { openWebUrl("https://thetvdb.com/series/${showIds.tvdb.id}/episodes/$tvdb") }
    }
    binding.viewEpisodeLinksImdb.run {
      isEnabled = !imdb.isNullOrBlank()
      alpha = if (isEnabled) 1F else 0.5F
      if (isEnabled) {
        onClick {
          try {
            startActivity(Intent(Intent.ACTION_VIEW, "imdb:///title/$imdb".toUri()))
          } catch (_: ActivityNotFoundException) {
            openWebUrl("https://www.imdb.com/title/$imdb")
          }
        }
      }
    }
  }
}
