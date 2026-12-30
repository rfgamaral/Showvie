package com.michaldrabik.data_remote.mdblist

import com.michaldrabik.data_remote.BuildConfig
import retrofit2.Call
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

internal interface MdbListAuthService {

  @FormUrlEncoded
  @POST("oauth/token/")
  fun exchange(
    @Field("code") code: String,
    @Field("code_verifier") verifier: String,
    @Field("client_id") clientId: String = BuildConfig.MDBLIST_CLIENT_ID,
    @Field("redirect_uri") redirectUri: String = MdbListSession.REDIRECT,
    @Field("grant_type") grant: String = "authorization_code",
  ): Call<Tokens>

  @FormUrlEncoded
  @POST("oauth/token/")
  fun refresh(
    @Field("refresh_token") refreshToken: String,
    @Field("client_id") clientId: String = BuildConfig.MDBLIST_CLIENT_ID,
    @Field("grant_type") grant: String = "refresh_token",
  ): Call<Tokens>

  @FormUrlEncoded
  @POST("oauth/revoke_token/")
  fun revoke(
    @Field("token") token: String,
    @Field("token_type_hint") type: String,
    @Field("client_id") clientId: String = BuildConfig.MDBLIST_CLIENT_ID,
  ): Call<Unit>

  @GET("user")
  fun profile(
    @Header("Authorization") authorization: String,
  ): Call<Profile>

  data class Tokens(
    val access_token: String,
    val refresh_token: String,
    val expires_in: Long,
  )

  data class Profile(
    val username: String,
    val name: String? = null,
    val avatar_url: String? = null,
    val rate_limit: Long,
    val rate_limit_remaining: Long,
    val rate_limit_reset: Long,
  )
}
