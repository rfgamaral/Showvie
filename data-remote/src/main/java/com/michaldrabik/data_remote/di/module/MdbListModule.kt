package com.michaldrabik.data_remote.di.module

import com.michaldrabik.data_remote.mdblist.MdbListService
import com.michaldrabik.data_remote.mdblist.MdbListAuthService
import com.michaldrabik.data_remote.mdblist.MdbListSession
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object MdbListModule {

  @Provides
  @Singleton
  fun auth(
    @Named("okHttpBase") client: OkHttpClient,
    converter: MoshiConverterFactory,
  ): MdbListAuthService = retrofit(client, converter).create(MdbListAuthService::class.java)

  @Provides
  @Singleton
  fun api(
    @Named("okHttpBase") client: OkHttpClient,
    converter: MoshiConverterFactory,
    session: MdbListSession,
  ): MdbListService =
    retrofit(client.newBuilder().addInterceptor(session).build(), converter).create(MdbListService::class.java)

  private fun retrofit(
    client: OkHttpClient,
    converter: MoshiConverterFactory,
  ) = Retrofit
    .Builder()
    .baseUrl("https://api.mdblist.com/")
    .client(client)
    .addConverterFactory(converter)
    .build()
}
