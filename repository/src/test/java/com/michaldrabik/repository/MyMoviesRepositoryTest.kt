package com.michaldrabik.repository

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.data_local.LocalDataSource
import com.michaldrabik.data_local.database.model.MdbListSyncLog
import com.michaldrabik.repository.movies.MyMoviesRepository
import com.michaldrabik.repository.movies.MyMoviesRepository.Play
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Movie
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test

class MyMoviesRepositoryTest {
  @Test
  fun `history lists synced plays newest first and keeps an earlier local watch`() {
    val local = mockk<LocalDataSource>(relaxed = true)
    val movies = MyMoviesRepository(local, mockk(), mockk())
    val movie = Movie.EMPTY.copy(ids = Ids.EMPTY.copy(tmdb = IdTmdb(42)), createdAt = 10, updatedAt = 30)
    val key = MdbListSyncLog.MOVIE_PLAYS + 42
    coEvery { local.mdbListSyncLog.get(key) } returns listOf(MdbListSyncLog(key, 1, 20), MdbListSyncLog(key, 2, 30))

    val plays = runBlocking { movies.watchHistory(movie) }

    assertThat(plays).containsExactly(Play(30, 2), Play(20, 1), Play(10)).inOrder()
  }
}
