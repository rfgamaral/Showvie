package com.michaldrabik.showly2.di.module

import com.michaldrabik.showly2.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named

const val IS_DEVELOPMENT = BuildConfig.BUILD_TYPE != "release"

@Module
@InstallIn(SingletonComponent::class)
class BuildModule {

  @Provides
  @Named("isDevelopment")
  fun providesIsDevelopment(): Boolean = IS_DEVELOPMENT
}
