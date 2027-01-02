package com.michaldrabik.data_remote.mdblist

import android.content.SharedPreferences
import com.michaldrabik.data_remote.di.module.MdbListModule
import com.michaldrabik.data_remote.di.module.RetrofitModule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MdbListSessionTest {

  private val values = mutableMapOf<String, Any>()
  private val editor = mockk<SharedPreferences.Editor>()
  private val preferences = mockk<SharedPreferences>()
  private val requests = mutableListOf<Request>()
  private var userName: String? = null
  private val client = OkHttpClient
    .Builder()
    .addInterceptor { chain ->
      val request = chain.request()
      requests.add(request)
      val path = request.url.encodedPath
      val json = when (path) {
        "/oauth/token/" -> {
          val refresh = (request.body as FormBody).name(0) == "refresh_token"
          val access = if (refresh) "renewed" else "original"
          val expires = if (refresh) 2592000 else 60
          """{"access_token":"$access","refresh_token":"refresh-$access","expires_in":$expires}"""
        }
        "/user" ->
          """
          {
            "username":"tester", "name":${userName?.let { "\"$it\"" }}, "avatar_url":"https://example.com/avatar.png",
            "rate_limit":25000, "rate_limit_remaining":75, "rate_limit_reset":123
          }
        """
        else -> ""
      }
      Response
        .Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(if (path == "/limited") 429 else 200)
        .header("Retry-After", "90")
        .header("X-RateLimit-Limit", if (path == "/limited") "300" else "100000")
        .header("X-RateLimit-Remaining", if (path == "/limited") "0" else "74")
        .message("test")
        .body(json.toResponseBody())
        .build()
    }.build()
  private val auth = MdbListModule.auth(client, RetrofitModule.providesMoshiFactory(RetrofitModule.providesMoshi()))
  private val session = MdbListSession(preferences, auth)

  init {
    every { preferences.edit() } returns editor
    every { preferences.getString(any(), null) } answers { values[firstArg()] as String? }
    every { preferences.getLong(any(), any()) } answers { values[firstArg()] as Long? ?: secondArg() }
    every { editor.putString(any(), any()) } answers {
      values[firstArg()] = secondArg()
      editor
    }
    every { editor.putLong(any(), any()) } answers {
      values[firstArg()] = secondArg()
      editor
    }
    every { editor.remove(any()) } answers {
      values.remove(firstArg<String>())
      editor
    }
    every { editor.clear() } answers {
      values.clear()
      editor
    }
    every { editor.commit() } returns true
    every { editor.apply() } returns Unit
  }

  @Test
  fun `only the current state and exact callback can be exchanged once after restart`() {
    val old = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    val url = session.createAuthorizeUrl().toHttpUrl()
    assertEquals("mdblist.com", url.host)
    assertEquals("/oauth/authorize/", url.encodedPath)
    assertEquals("write", url.queryParameter("scope"))
    assertEquals(MdbListSession.REDIRECT, url.queryParameter("redirect_uri"))
    val state = url.queryParameter("state")
    val callback = "${MdbListSession.REDIRECT}?code=test&state=$state"
    val invalid = listOf(
      callback.replaceFirst("://", "://other."),
      callback.replace("state=$state", "state=$old"),
      callback.substringBefore("&state"),
      "$callback&state=duplicate",
      "${MdbListSession.FALLBACK}/unexpected?code=test&state=$state",
    )
    invalid.forEach { assertThrows(IllegalArgumentException::class.java) { runBlocking { session.authorize(it) } } }
    assertTrue(requests.isEmpty())

    runBlocking { MdbListSession(preferences, auth).authorize(callback) }
    val body = requests.first().body as FormBody
    val fields = (0 until body.size).associate { body.name(it) to body.value(it) }
    assertFalse(fields.containsKey("client_secret"))
    assertEquals(MdbListSession.REDIRECT, fields.getValue("redirect_uri"))
    val verifier = fields.getValue("code_verifier")
    assertEquals(
      url.queryParameter("code_challenge"),
      verifier
        .encodeUtf8()
        .sha256()
        .base64Url()
        .trimEnd('='),
    )
    assertEquals("tester", session.username)
    assertEquals(25000L, session.dailyLimit)
    assertThrows(IllegalArgumentException::class.java) { runBlocking { session.authorize(callback) } }
  }

  @Test
  fun `a rejected write cannot be retried under a different account`() {
    val state = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    runBlocking { session.authorize("${MdbListSession.FALLBACK}?code=test&state=$state") }
    val calls = mutableListOf<Request>()
    val api = OkHttpClient
      .Builder()
      .addInterceptor(session)
      .addInterceptor { chain ->
        calls += chain.request()
        values["username"] = "another-user"
        values["access_token"] = "another-token"
        Response
          .Builder()
          .request(chain.request())
          .protocol(Protocol.HTTP_1_1)
          .code(401)
          .message("Unauthorized")
          .body("".toResponseBody())
          .build()
      }.build()
    val request = Request
      .Builder()
      .url("https://api.mdblist.com/sync/watched")
      .post(FormBody.Builder().build())
      .build()

    assertThrows(IOException::class.java) { api.newCall(request).execute() }
    assertEquals("Bearer renewed", calls.single().header("Authorization"))
  }

  @Test
  fun `expired and denied attempts cannot be reused`() {
    val state = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    val callback = "${MdbListSession.REDIRECT}?code=test&state=$state"
    values["oauth_started"] = 1L
    assertThrows(IllegalArgumentException::class.java) { runBlocking { session.authorize(callback) } }
    val valid = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    val denied = "${MdbListSession.REDIRECT}?error=access_denied&state=$valid"
    assertThrows(IllegalArgumentException::class.java) { runBlocking { session.authorize(denied) } }
    val replay = "${MdbListSession.REDIRECT}?code=test&state=$valid"
    assertThrows(IllegalArgumentException::class.java) { runBlocking { session.authorize(replay) } }
    assertTrue(requests.isEmpty())
    assertFalse(session.isAuthorized())
  }

  @Test
  fun `fallback refresh quota cooldown and sign out use the connected account`() {
    val state = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    runBlocking { session.authorize("${MdbListSession.FALLBACK}?code=test&state=$state") }
    val api = OkHttpClient
      .Builder()
      .addInterceptor(session)
      .addInterceptor(client.interceptors.single())
      .build()
    val request = Request.Builder().url("https://api.mdblist.com/limited").build()
    api.newCall(request.newBuilder().url("https://api.mdblist.com/user").build()).execute().close()
    assertEquals("Bearer renewed", requests.last().header("Authorization"))
    assertFalse(session.isRateLimited)
    api.newCall(request).execute().close()
    assertTrue(session.isRateLimited)
    assertEquals(100000L, session.dailyLimit)
    assertEquals(74L, session.remaining)
    assertThrows(IOException::class.java) { api.newCall(request).execute() }
    runBlocking { session.revoke() }
    assertFalse(session.isAuthorized())
    val revocations = requests.takeLast(2).map { it.body as FormBody }
    assertEquals(listOf("renewed", "refresh-renewed"), revocations.map { it.value(0) })
    assertEquals(listOf("access_token", "refresh_token"), revocations.map { it.value(1) })
    assertTrue(requests.takeLast(2).all { it.url.encodedPath == "/oauth/revoke_token/" })
    assertThrows(IOException::class.java) { api.newCall(request).execute() }
  }

  @Test
  fun `account follows the connected profile until sign out`() {
    assertNull(session.account.value)
    val state = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    runBlocking { session.authorize("${MdbListSession.REDIRECT}?code=test&state=$state") }
    val account = MdbListSession.Account("tester", "tester", "https://example.com/avatar.png")
    assertEquals(account, session.account.value)

    userName = "Test User"
    runBlocking { session.refreshProfile() }
    assertEquals(account.copy(name = "Test User"), session.account.value)

    runBlocking { session.revoke() }
    assertNull(session.account.value)
  }

  @Test
  fun `profile is saved only for the connected account and deleted on sign out`() {
    val state = session.createAuthorizeUrl().toHttpUrl().queryParameter("state")
    runBlocking { session.authorize("${MdbListSession.REDIRECT}?code=test&state=$state") }
    session.saveProfile("another-user", "another")
    assertNull(session.savedProfile)
    session.saveProfile("tester", "profile")
    assertEquals("profile", session.savedProfile)

    runBlocking { session.revoke() }
    assertNull(session.savedProfile)
    session.saveProfile("tester", "late")
    assertNull(session.savedProfile)
  }
}
