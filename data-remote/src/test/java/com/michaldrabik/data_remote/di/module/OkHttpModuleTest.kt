package com.michaldrabik.data_remote.di.module

import com.michaldrabik.data_remote.tmdb.TmdbInterceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OkHttpModuleTest {
  @Test
  fun serviceClientsShareTheNetworkPoolAndKeepTheirOwnInterceptors() {
    val account = OkHttpClient()
    val logging = HttpLoggingInterceptor()
    val auth = TmdbInterceptor()
    val catalog = OkHttpModule.providesTmdbOkHttp(account, logging, auth)
    val aws = OkHttpModule.providesAwsOkHttp(account, logging)

    assertSame(account.connectionPool, catalog.connectionPool)
    assertSame(account.connectionPool, aws.connectionPool)
    assertTrue(account.interceptors.isEmpty())
    assertEquals(listOf(auth, logging), catalog.interceptors)
    assertEquals(listOf(logging), aws.interceptors)
  }
}
