package com.michaldrabik.data_remote.di.module

import android.net.ConnectivityManager
import android.net.Network
import com.michaldrabik.data_remote.BuildConfig
import com.michaldrabik.data_remote.tmdb.TmdbInterceptor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.time.Duration
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object OkHttpModule {

  private val TIMEOUT_DURATION = Duration.ofSeconds(60)

  @Provides
  @Singleton
  @Named("okHttpBase")
  fun providesBaseOkHttp(networks: ConnectivityManager): OkHttpClient {
    val client = OkHttpClient
      .Builder()
      .writeTimeout(TIMEOUT_DURATION)
      .readTimeout(TIMEOUT_DURATION)
      .callTimeout(TIMEOUT_DURATION)
      .build()
    networks.registerDefaultNetworkCallback(
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = client.connectionPool.evictAll()

        override fun onLost(network: Network) = client.connectionPool.evictAll()
      },
    )
    return client
  }

  @Provides
  @Singleton
  @Named("okHttpTmdb")
  fun providesTmdbOkHttp(
    @Named("okHttpBase") client: OkHttpClient,
    httpLoggingInterceptor: HttpLoggingInterceptor,
    tmdbInterceptor: TmdbInterceptor,
  ) = client
    .newBuilder()
    .addInterceptor(tmdbInterceptor)
    .addInterceptor(httpLoggingInterceptor)
    .build()

  @Provides
  @Singleton
  @Named("okHttpAws")
  fun providesAwsOkHttp(
    @Named("okHttpBase") client: OkHttpClient,
    httpLoggingInterceptor: HttpLoggingInterceptor,
  ) = client
    .newBuilder()
    .addInterceptor(httpLoggingInterceptor)
    .build()

  @Provides
  @Singleton
  fun providesHttpLoggingInterceptor(): HttpLoggingInterceptor =
    HttpLoggingInterceptor().apply {
      redactHeader("Authorization")
      level = when {
        BuildConfig.DEBUG -> HttpLoggingInterceptor.Level.BODY
        else -> HttpLoggingInterceptor.Level.NONE
      }
    }
}
