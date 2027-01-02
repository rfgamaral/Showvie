package com.michaldrabik.data_remote.mdblist

import android.annotation.SuppressLint
import android.content.SharedPreferences
import com.michaldrabik.data_remote.BuildConfig
import com.michaldrabik.data_remote.mdblist.MdbListAuthService.Profile
import com.michaldrabik.data_remote.mdblist.MdbListAuthService.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import retrofit2.HttpException
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit.MINUTES
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@SuppressLint("ApplySharedPref")
@Singleton
class MdbListSession @Inject internal constructor(
  @Named("networkPreferences") private val preferences: SharedPreferences,
  private val auth: MdbListAuthService,
) : Interceptor {

  companion object {
    const val REDIRECT = BuildConfig.MDBLIST_REDIRECT_URI
    internal const val FALLBACK = "showvie://mdblist"
    private const val VERIFIER = "pkce_verifier"
    private const val STATE = "oauth_state"
    private const val STARTED = "oauth_started"
    private const val ACCESS = "access_token"
    private const val REFRESH = "refresh_token"
    private const val EXPIRES = "expires_at"
    private const val USER = "username"
    private const val NAME = "name"
    private const val AVATAR = "avatar"
    private const val LIMIT = "daily_limit"
    private const val REMAINING = "remaining"
    private const val RESET = "reset_at"
    private const val RETRY = "retry_at"
    private const val PROFILE = "profile"

    fun isCallback(url: String) = url.substringBefore('?') in setOf(REDIRECT, FALLBACK)
  }

  val isConfigured get() = BuildConfig.MDBLIST_CLIENT_ID.isNotBlank()
  val username get() = preferences.getString(USER, null)
  val dailyLimit get() = preferences.getLong(LIMIT, 0)
  val remaining get() = preferences.getLong(REMAINING, 0)
  val resetAt get() = preferences.getLong(RESET, 0)
  val retryAt get() = preferences.getLong(RETRY, 0)
  val isRateLimited get() = System.currentTimeMillis() / 1000 < retryAt
  val hasProfile get() = preferences.getString(AVATAR, null) != null
  val savedProfile get() = preferences.getString(PROFILE, null)
  val account: StateFlow<Account?> get() = accountState
  private val accountState by lazy { MutableStateFlow(storedAccount()) }
  private val accessToken get() = preferences.getString(ACCESS, null)

  fun isAuthorized() = accessToken != null

  @Synchronized
  fun createAuthorizeUrl(): String {
    val random = SecureRandom()

    fun nonce() =
      ByteArray(32)
        .also(random::nextBytes)
        .toByteString()
        .base64Url()
        .trimEnd('=')
    val verifier = nonce()
    val state = nonce()
    check(
      preferences
        .edit()
        .putString(VERIFIER, verifier)
        .putString(STATE, state)
        .putLong(STARTED, System.currentTimeMillis())
        .commit(),
    )
    return "https://mdblist.com/oauth/authorize/"
      .toHttpUrl()
      .newBuilder()
      .addQueryParameter("client_id", BuildConfig.MDBLIST_CLIENT_ID)
      .addQueryParameter("redirect_uri", REDIRECT)
      .addQueryParameter("response_type", "code")
      .addQueryParameter("scope", "write")
      .addQueryParameter("state", state)
      .addQueryParameter(
        "code_challenge",
        verifier
          .encodeUtf8()
          .sha256()
          .base64Url()
          .trimEnd('='),
      ).addQueryParameter("code_challenge_method", "S256")
      .build()
      .toString()
  }

  suspend fun authorize(url: String) =
    withContext(Dispatchers.IO) {
      synchronized(this@MdbListSession) {
        require(isCallback(url) && '#' !in url)
        val callback = url.replaceFirst(FALLBACK, REDIRECT).toHttpUrl()
        val state = callback.queryParameterValues("state").singleOrNull()
        require(!state.isNullOrBlank() && state == preferences.getString(STATE, null))
        val verifier = requireNotNull(preferences.getString(VERIFIER, null))
        val elapsed = System.currentTimeMillis() - preferences.getLong(STARTED, 0)
        check(
          preferences
            .edit()
            .remove(VERIFIER)
            .remove(STATE)
            .remove(STARTED)
            .commit(),
        )
        require(elapsed in 0..MINUTES.toMillis(15) && "error" !in callback.queryParameterNames)
        val code = callback.queryParameterValues("code").singleOrNull()
        require(!code.isNullOrBlank())
        val response = auth.exchange(code, verifier).execute()
        val tokens = response.body() ?: throw HttpException(response)
        try {
          val profile = auth.profile("Bearer ${tokens.access_token}").execute()
          val user = profile.body() ?: throw HttpException(profile)
          save(
            tokens,
            preferences
              .edit()
              .putProfile(user),
          )
          accountState.value = storedAccount()
        } catch (error: Exception) {
          revokeTokens(tokens.access_token, tokens.refresh_token)?.let(error::addSuppressed)
          throw error
        }
      }
    }

  suspend fun refreshProfile() =
    withContext(Dispatchers.IO) {
      val bearer = token()
      val response = auth.profile("Bearer $bearer").execute()
      val user = response.body() ?: throw HttpException(response)
      synchronized(this@MdbListSession) {
        if (accessToken == bearer) {
          preferences.edit().putProfile(user).apply()
          accountState.value = storedAccount()
        }
      }
    }

  @Synchronized
  fun saveProfile(
    username: String,
    profile: String,
  ) {
    if (username == this.username) preferences.edit().putString(PROFILE, profile).apply()
  }

  private fun SharedPreferences.Editor.putProfile(user: Profile) =
    putString(USER, user.username)
      .putString(NAME, user.name)
      .putString(AVATAR, user.avatar_url.orEmpty())
      .putLong(LIMIT, user.rate_limit)
      .putLong(REMAINING, user.rate_limit_remaining)
      .putLong(RESET, user.rate_limit_reset)

  private fun storedAccount(): Account? {
    if (!isAuthorized()) return null
    return username?.let { user ->
      Account(
        username = user,
        name = preferences.getString(NAME, null)?.takeIf { it.isNotBlank() } ?: user,
        avatarUrl = preferences.getString(AVATAR, null)?.takeIf { it.isNotBlank() },
      )
    }
  }

  private fun save(
    tokens: Tokens,
    editor: SharedPreferences.Editor,
  ) {
    require(tokens.access_token.isNotBlank() && tokens.refresh_token.isNotBlank() && tokens.expires_in > 0)
    check(
      editor
        .putString(ACCESS, tokens.access_token)
        .putString(REFRESH, tokens.refresh_token)
        .putLong(EXPIRES, System.currentTimeMillis() + tokens.expires_in * 1000)
        .commit(),
    )
  }

  suspend fun revoke() =
    withContext(Dispatchers.IO) {
      synchronized(this@MdbListSession) {
        val access = accessToken
        val refresh = preferences.getString(REFRESH, null)
        check(preferences.edit().clear().commit())
        accountState.value = null
        revokeTokens(access, refresh)?.let { throw it }
        Unit
      }
    }

  private fun revokeTokens(
    access: String?,
    refresh: String?,
  ): IOException? {
    var failure: IOException? = null
    for ((type, token) in listOf(ACCESS to access, REFRESH to refresh)) {
      if (token.isNullOrBlank()) continue
      try {
        if (!auth.revoke(token, type).execute().isSuccessful) failure = IOException("MDBList revocation failed")
      } catch (error: IOException) {
        failure = error
      }
    }
    return failure
  }

  @Synchronized
  private fun token(rejected: String? = null): String {
    val current = accessToken ?: throw IOException("MDBList is disconnected")
    if (rejected != null && rejected != current) return current
    if (rejected == null && System.currentTimeMillis() + MINUTES.toMillis(5) < preferences.getLong(EXPIRES, 0)) {
      return current
    }
    val refresh = preferences.getString(REFRESH, null) ?: throw IOException("Missing refresh token")
    val response = auth.refresh(refresh).execute()
    val tokens = response.body()
    if (tokens == null) {
      if (response.code() in listOf(400, 401)) {
        preferences.edit().clear().commit()
        accountState.value = null
      }
      throw IOException("MDBList refresh failed (${response.code()})")
    }
    save(tokens, preferences.edit())
    return tokens.access_token
  }

  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    if (request.url.host != "api.mdblist.com" || !request.url.isHttps) throw IOException("Invalid MDBList endpoint")
    if (isRateLimited) throw IOException("MDBList request limit reached")

    fun send(token: String) = chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
    val user = username
    var bearer = token()
    var response = send(bearer)
    if (response.code == 401) {
      response.close()
      bearer = synchronized(this) {
        if (username != user) throw IOException("MDBList account changed")
        token(bearer)
      }
      response = send(bearer)
    }
    synchronized(this) {
      if (accessToken == bearer) {
        val editor = preferences.edit()
        if (response.isSuccessful) {
          response.header("X-RateLimit-Limit")?.toLongOrNull()?.let { editor.putLong(LIMIT, it) }
          response.header("X-RateLimit-Remaining")?.toLongOrNull()?.let { editor.putLong(REMAINING, it) }
          response.header("X-RateLimit-Reset")?.toLongOrNull()?.let { editor.putLong(RESET, it) }
        } else if (response.code == 429) {
          response.header("Retry-After")?.toLongOrNull()?.let {
            editor.putLong(RETRY, maxOf(retryAt, System.currentTimeMillis() / 1000 + it))
          }
        }
        editor.apply()
      }
    }
    return response
  }

  data class Account(
    val username: String,
    val name: String,
    val avatarUrl: String?,
  )
}
