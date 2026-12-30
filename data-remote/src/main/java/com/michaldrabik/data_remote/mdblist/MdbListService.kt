package com.michaldrabik.data_remote.mdblist

import com.michaldrabik.data_remote.mdblist.model.Activities
import com.michaldrabik.data_remote.mdblist.model.Deleted
import com.michaldrabik.data_remote.mdblist.model.DiscussionPage
import com.michaldrabik.data_remote.mdblist.model.Dropped
import com.michaldrabik.data_remote.mdblist.model.EpisodePlays
import com.michaldrabik.data_remote.mdblist.model.ListDetails
import com.michaldrabik.data_remote.mdblist.model.ListItem
import com.michaldrabik.data_remote.mdblist.model.ListItems
import com.michaldrabik.data_remote.mdblist.model.ListOrder
import com.michaldrabik.data_remote.mdblist.model.MdbList
import com.michaldrabik.data_remote.mdblist.model.Media
import com.michaldrabik.data_remote.mdblist.model.Message
import com.michaldrabik.data_remote.mdblist.model.MovieHistory
import com.michaldrabik.data_remote.mdblist.model.MovieIds
import com.michaldrabik.data_remote.mdblist.model.MoviePlays
import com.michaldrabik.data_remote.mdblist.model.MovieState
import com.michaldrabik.data_remote.mdblist.model.PlayRemoval
import com.michaldrabik.data_remote.mdblist.model.Posted
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.michaldrabik.data_remote.mdblist.model.RatingItem
import com.michaldrabik.data_remote.mdblist.model.RemovePlays
import com.michaldrabik.data_remote.mdblist.model.SavedList
import com.michaldrabik.data_remote.mdblist.model.SyncPage
import com.michaldrabik.data_remote.mdblist.model.SyncRequest
import com.michaldrabik.data_remote.mdblist.model.WatchedItem
import com.michaldrabik.data_remote.mdblist.model.WriteResult
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

internal interface MdbListService {

  @GET("{provider}/{type}/{id}/")
  suspend fun media(
    @Path("provider") provider: String,
    @Path("type") type: String,
    @Path("id") id: String,
  ): Media

  @GET("users/{username}")
  suspend fun profile(
    @Path("username") username: String,
  ): Profile

  @GET("discussion/tmdb/{type}/{id}?limit=100")
  suspend fun discussion(
    @Path("type") type: String,
    @Path("id") id: Long,
    @Query("offset") offset: Int,
  ): DiscussionPage

  @GET("discussion/comments/{id}/replies?limit=100")
  suspend fun replies(
    @Path("id") id: Long,
    @Query("offset") offset: Int,
  ): DiscussionPage

  @POST("discussion/tmdb/{type}/{id}")
  suspend fun postComment(
    @Path("type") type: String,
    @Path("id") id: Long,
    @Body message: Message,
  ): Posted

  @POST("discussion/comments/{id}/replies")
  suspend fun postReply(
    @Path("id") id: Long,
    @Body message: Message,
  ): Posted

  @DELETE("discussion/{type}/{id}")
  suspend fun deletePost(
    @Path("type") type: String,
    @Path("id") id: Long,
  ): Deleted

  @GET("sync/last_activities")
  suspend fun activities(): Activities

  @GET("sync/watched?extended=ids_only&limit=1000")
  suspend fun watched(
    @Query("cursor") cursor: String?,
  ): Response<SyncPage<WatchedItem>>

  @GET("sync/watched?mediatype=movie&plays=all&limit=1000")
  suspend fun moviePlays(
    @Query("cursor") cursor: String?,
  ): Response<MoviePlays>

  @GET("sync/watched?mediatype=episode&plays=all&limit=1000")
  suspend fun episodePlays(
    @Query("cursor") cursor: String?,
  ): Response<EpisodePlays>

  @POST("sync/watched/plays/remove")
  suspend fun removePlays(
    @Body request: RemovePlays,
  ): PlayRemoval

  @GET("sync/history/movie/tmdb/{id}")
  suspend fun movieHistory(
    @Path("id") id: Long,
  ): MovieHistory

  @POST("sync/state/movie/tmdb")
  suspend fun movieState(
    @Body request: MovieIds,
  ): MovieState

  @GET("sync/ratings?limit=1000")
  suspend fun ratings(
    @Query("cursor") cursor: String?,
  ): Response<SyncPage<RatingItem>>

  @GET("sync/dropped?limit=1000")
  suspend fun dropped(
    @Query("cursor") cursor: String?,
  ): Response<SyncPage<Dropped>>

  @GET("watchlist/items?limit=1000")
  suspend fun watchlist(
    @Query("cursor") cursor: String?,
  ): Response<SyncPage<ListItem>>

  @GET("lists/user")
  suspend fun lists(): List<MdbList>

  @GET("lists/{id}/items?limit=1000&sort=usort&unified=true")
  suspend fun listItems(
    @Path("id") id: Long,
    @Query("cursor") cursor: String?,
  ): Response<List<ListItem>>

  @POST("lists/user/add")
  suspend fun createList(
    @Body list: ListDetails,
  ): SavedList

  @PUT("lists/{id}")
  suspend fun updateList(
    @Path("id") id: Long,
    @Body list: ListDetails,
  ): SavedList

  @DELETE("lists/{id}")
  suspend fun deleteList(
    @Path("id") id: Long,
  ): WriteResult

  @POST("lists/{id}/items/reorder")
  suspend fun reorder(
    @Path("id") id: Long,
    @Body order: ListOrder,
  ): WriteResult

  @POST("lists/{id}/items/{action}")
  suspend fun changeList(
    @Path("id") id: Long,
    @Path("action") action: String,
    @Body items: ListItems,
  ): WriteResult

  @POST("{endpoint}")
  suspend fun write(
    @Path("endpoint", encoded = true) endpoint: String,
    @Body request: SyncRequest,
  ): WriteResult
}
