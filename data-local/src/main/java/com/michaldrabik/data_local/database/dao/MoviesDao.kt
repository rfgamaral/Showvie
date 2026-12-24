package com.michaldrabik.data_local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.michaldrabik.data_local.database.model.Movie
import com.michaldrabik.data_local.database.model.MovieSearch
import com.michaldrabik.data_local.sources.MoviesLocalDataSource

@Dao
interface MoviesDao :
  BaseDao<Movie>,
  MoviesLocalDataSource {

  @Query("SELECT * FROM movies")
  override suspend fun getAll(): List<Movie>

  @Query("SELECT * FROM movies WHERE id_tmdb IN (:ids)")
  override suspend fun getAll(ids: List<Long>): List<Movie>

  @Query("SELECT movies.id_tmdb, movies.title FROM movies")
  override suspend fun getAllForSearch(): List<MovieSearch>

  @Transaction
  override suspend fun getAllChunked(ids: List<Long>): List<Movie> =
    ids
      .chunked(500)
      .fold(
        mutableListOf(),
      ) { acc, chunk ->
        acc += getAll(chunk)
        acc
      }

  @Query("SELECT * FROM movies WHERE id_tmdb == :tmdbId")
  override suspend fun getById(tmdbId: Long): Movie?

  @Query("SELECT * FROM movies WHERE id_imdb == :imdbId")
  override suspend fun getById(imdbId: String): Movie?

  @Query("DELETE FROM movies where id_tmdb == :tmdbId")
  override suspend fun deleteById(tmdbId: Long)

  @Transaction
  override suspend fun upsert(movies: List<Movie>) {
    val result = insert(movies)

    val updateList = mutableListOf<Movie>()
    result.forEachIndexed { index, id ->
      if (id == -1L && movies[index].updatedAt > 0) {
        updateList.add(movies[index])
      }
    }
    if (updateList.isNotEmpty()) {
      update(updateList)
    }
  }
}
