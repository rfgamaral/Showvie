package com.michaldrabik.ui_progress.progress.cases

import com.michaldrabik.common.Config
import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.common.extensions.nowUtc
import com.michaldrabik.common.extensions.toMillis
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.Episode
import com.michaldrabik.repository.OnHoldItemsRepository
import com.michaldrabik.repository.PinnedItemsRepository
import com.michaldrabik.repository.RatingsRepository
import com.michaldrabik.repository.TranslationsRepository
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.repository.mappers.Mappers
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.repository.shows.ShowsRepository
import com.michaldrabik.ui_base.dates.DateFormatProvider
import com.michaldrabik.ui_base.utilities.extensions.removeDiacritics
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.ProgressNextEpisodeType.LAST_WATCHED
import com.michaldrabik.ui_model.ProgressType
import com.michaldrabik.ui_progress.R
import com.michaldrabik.ui_progress.helpers.ProgressItemsSorter
import com.michaldrabik.ui_progress.helpers.TranslationsBundle
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem.Filters.Filter
import com.michaldrabik.ui_progress.progress.recycler.ProgressListItem.Header.Type
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressItemsCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val localSource: LocalDataSource,
  private val mappers: Mappers,
  private val showsRepository: ShowsRepository,
  private val translationsRepository: TranslationsRepository,
  private val settingsRepository: SettingsRepository,
  private val filtersCase: ProgressFiltersCase,
  private val pinnedItemsRepository: PinnedItemsRepository,
  private val onHoldItemsRepository: OnHoldItemsRepository,
  private val ratingsRepository: RatingsRepository,
  private val imagesProvider: ShowImagesProvider,
  private val dateFormatProvider: DateFormatProvider,
  private val sorter: ProgressItemsSorter,
) {

  suspend fun loadItems(
    searchQuery: String,
    isWidget: Boolean = false,
  ): List<ProgressListItem> =
    withContext(dispatchers.IO) {
      val nowUtc = nowUtc()

      val dateFormat = dateFormatProvider.loadFullDayFormat()
      val language = translationsRepository.getLanguage()
      val nextEpisodeType = settingsRepository.progressNextEpisodeType
      val progressUpcomingDays = settingsRepository.progressUpcomingDays
      val isUpcomingEnabled = progressUpcomingDays > 0
      val filtersItem = loadFiltersItem(isUpcomingEnabled, isWidget)
      val dropped = filtersItem.active == Filter.DROPPED
      val upcomingLimit = if (dropped) Long.MAX_VALUE else nowUtc.plusDays(progressUpcomingDays).toMillis()
      val spoilers = settingsRepository.spoilers.getAll()

      val shows = if (dropped) {
        localSource.archiveShows.getDropped().map { mappers.show.fromDatabase(it) }
      } else {
        showsRepository.myShows.loadAll()
      }
      val items = shows
        .map { show ->
          async {
            val isOnHold = !dropped && onHoldItemsRepository.isOnHold(show)
            val lastWatched = localSource.episodes.getLastWatched(show.tmdbId)
            val resumeFrom = lastWatched.takeIf { nextEpisodeType == LAST_WATCHED }
            val inProgress = findNextEpisode(show.tmdbId, resumeFrom, nowUtc.toMillis(), upcomingLimit)
            val isLater = inProgress == null &&
              !dropped &&
              !isWidget &&
              lastWatched == null
            val nextEpisode = if (isLater || (inProgress == null && isOnHold && !isWidget)) {
              findNextEpisode(show.tmdbId, resumeFrom, nowUtc.toMillis(), Long.MAX_VALUE)
            } else {
              inProgress
            }

            val episodeUi = nextEpisode?.let { mappers.episode.fromDatabase(it) }
            val seasonUi = nextEpisode?.let { ep ->
              localSource.seasons.getById(ep.idSeason)?.let {
                mappers.season.fromDatabase(it)
              }
            }
            val isUpcoming = nextEpisode?.firstAired?.isAfter(nowUtc) == true

            ProgressListItem.Episode(
              show = if (dropped) {
                show.copy(updatedAt = localSource.episodes.getLatestWatchTime(show.tmdbId) ?: 0L)
              } else {
                show
              },
              image = Image.createUnavailable(ImageType.POSTER),
              episode = episodeUi,
              season = seasonUi,
              totalCount = 0,
              watchedCount = 0,
              isWatched = nextEpisode?.isWatched == true,
              isUpcoming = isUpcoming,
              isPinned = false,
              isOnHold = isOnHold,
              isDropped = dropped,
              isLater = isLater,
              spoilers = spoilers,
              dateFormat = dateFormat,
              sortOrder = filtersItem.sortOrder,
            )
          }
        }.awaitAll()

      val validItems = items.filter {
        dropped ||
          it.isLater ||
          (it.isOnHold && !isWidget) ||
          ((isUpcomingEnabled || !it.isUpcoming) && it.episode?.firstAired != null)
      }

      val filledItems = validItems
        .map {
          async {
            val image = imagesProvider.findCachedImage(it.show, ImageType.POSTER)
            val rating = ratingsRepository.shows.loadRatings(listOf(it.show))
            val isPinned = !dropped && pinnedItemsRepository.isItemPinned(it.show)

            var translations: TranslationsBundle? = null
            if (language != Config.DEFAULT_LANGUAGE) {
              translations = TranslationsBundle(
                show = translationsRepository.loadTranslation(it.show, language, onlyLocal = true),
                episode = it.episode?.let { episode ->
                  translationsRepository.loadTranslation(episode, it.show.ids.tmdb, language, onlyLocal = true)
                },
              )
            }

            val (total, watched) = when (settingsRepository.progressPercentType) {
              ProgressType.AIRED -> {
                awaitAll(
                  async { localSource.episodes.getTotalCount(it.show.tmdbId, nowUtc.toMillis()) },
                  async { localSource.episodes.getWatchedCount(it.show.tmdbId, nowUtc.toMillis()) },
                )
              }

              ProgressType.ALL -> {
                awaitAll(
                  async { localSource.episodes.getTotalCount(it.show.tmdbId) },
                  async { localSource.episodes.getWatchedCount(it.show.tmdbId) },
                )
              }
            }

            it.copy(
              image = image,
              isPinned = isPinned,
              translations = translations,
              userRating = rating.firstOrNull()?.rating,
              watchedCount = watched,
              totalCount = if (dropped && it.episode == null) maxOf(total, it.show.airedEpisodes) else total,
            )
          }
        }.awaitAll()

      val filteredItems = filterByQuery(searchQuery, filledItems)
      val groupedItems = if (dropped) {
        filteredItems.sortedWith(sorter.sort(filtersItem.sortOrder, filtersItem.sortType))
      } else {
        groupItems(filteredItems, filtersItem)
      }

      if (groupedItems.isNotEmpty() ||
        filtersItem.active != null ||
        (!isWidget && localSource.archiveShows.getDropped().isNotEmpty())
      ) {
        listOf(filtersItem) + groupedItems
      } else {
        groupedItems
      }
    }

  suspend fun loadWidgetItems(searchQuery: String = "") = loadItems(searchQuery, isWidget = true)

  private suspend fun findNextEpisode(
    showId: Long,
    resumeFrom: Episode?,
    now: Long,
    upcomingLimit: Long,
  ): Episode? =
    localSource.episodes.getNextUnwatched(
      showTmdbId = showId,
      now = now,
      upcomingLimit = upcomingLimit,
      lastSeason = resumeFrom?.seasonNumber ?: 0,
      lastEpisode = resumeFrom?.episodeNumber ?: 0,
    )

  private fun filterByQuery(
    query: String,
    items: List<ProgressListItem.Episode>,
  ) = items.filter {
    it.show.title
      .removeDiacritics()
      .contains(query, true) ||
      it.episode
        ?.title
        ?.removeDiacritics()
        ?.contains(query, true) == true ||
      it.translations
        ?.show
        ?.title
        ?.removeDiacritics()
        ?.contains(query, true) == true ||
      it.translations
        ?.episode
        ?.title
        ?.removeDiacritics()
        ?.contains(query, true) == true
  }

  private suspend fun groupItems(
    items: List<ProgressListItem.Episode>,
    filters: ProgressListItem.Filters,
  ): List<ProgressListItem> =
    coroutineScope {
      val (newItems, pinnedItems, onHoldItems) = awaitAll(
        async {
          if (filters.newAtTop) {
            items
              .filter { it.isNew() && !it.isOnHold && !it.isPinned }
              .sortedWith(sorter.sort(filters.sortOrder, filters.sortType))
          } else {
            emptyList()
          }
        },
        async {
          items
            .filter { it.isPinned }
            .sortedWith(
              compareByDescending<ProgressListItem.Episode> { it.isNew() }
                then sorter.sort(filters.sortOrder, filters.sortType),
            )
        },
        async {
          items
            .filter { it.isOnHold }
            .sortedWith(
              compareByDescending<ProgressListItem.Episode> { it.isNew() }
                then sorter.sort(filters.sortOrder, filters.sortType),
            )
        },
      )

      val (laterItems, currentItems) = (items - newItems.toSet() - pinnedItems.toSet() - onHoldItems.toSet())
        .partition { it.isLater }
      val groupedItems = currentItems.groupBy { !it.isUpcoming }

      val (airedItems, upcomingItems) = awaitAll(
        async {
          ((groupedItems[true] ?: emptyList()))
            .sortedWith(sorter.sort(filters.sortOrder, filters.sortType))
        },
        async {
          ((groupedItems[false] ?: emptyList()))
            .sortedBy { it.episode?.firstAired?.toMillis() }
        },
      )

      buildList {
        val hasNoFiltersActive = filters.active == null
        if (hasNoFiltersActive) {
          addAll(pinnedItems)
          addAll(newItems)
          addAll(airedItems)
        }
        if (upcomingItems.isNotEmpty() && (filters.active == Filter.UPCOMING || hasNoFiltersActive)) {
          val isCollapsed = settingsRepository.isProgressUpcomingCollapsed
          val upcomingHeader = ProgressListItem.Header.create(
            Type.UPCOMING,
            R.string.textWatchlistIncoming,
            isCollapsed,
          )
          addAll(listOf(upcomingHeader))
          if (!isCollapsed) addAll(upcomingItems)
        }
        if (onHoldItems.isNotEmpty() && (filters.active == Filter.ON_HOLD || hasNoFiltersActive)) {
          val isCollapsed = settingsRepository.isProgressOnHoldCollapsed
          val onHoldHeader = ProgressListItem.Header.create(Type.ON_HOLD, R.string.textOnHold, isCollapsed)
          addAll(listOf(onHoldHeader))
          if (!isCollapsed) addAll(onHoldItems)
        }
        if (laterItems.isNotEmpty() && hasNoFiltersActive) {
          val isCollapsed = settingsRepository.isProgressLaterCollapsed
          add(ProgressListItem.Header.create(Type.LATER, R.string.textLater, isCollapsed))
          if (!isCollapsed) addAll(laterItems.sortedWith(compareBy(nullsLast()) { it.episode?.firstAired?.toMillis() }))
        }
      }
    }

  private fun loadFiltersItem(
    isUpcomingEnabled: Boolean,
    isWidget: Boolean,
  ): ProgressListItem.Filters =
    ProgressListItem.Filters(
      newAtTop = settingsRepository.sorting.progressShowsNewAtTop,
      sortOrder = settingsRepository.sorting.progressShowsSortOrder,
      sortType = settingsRepository.sorting.progressShowsSortType,
      active = if (isWidget) null else filtersCase.active,
      isUpcomingEnabled = isUpcomingEnabled,
    )
}
