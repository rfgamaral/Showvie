package com.michaldrabik.ui_profile.cases

import com.michaldrabik.common.extensions.nowUtcMillis
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit.MINUTES
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileMdbListCase @Inject constructor(
  private val api: MdbListApi,
  private val session: MdbListSession,
) {

  companion object {
    private val CACHE_DURATION = MINUTES.toMillis(15)
  }

  private val profiles = ConcurrentHashMap<String, Cached>()

  suspend fun loadProfile(username: String): Profile? {
    val cached = profiles[username]
    if (cached != null && nowUtcMillis() - cached.time < CACHE_DURATION) return cached.profile
    return try {
      session.refreshProfile()
      api.fetchProfile(username).also { profiles[username] = Cached(it, nowUtcMillis()) }
    } catch (error: Exception) {
      rethrowCancellation(error)
      cached?.profile
    }
  }

  private data class Cached(
    val profile: Profile,
    val time: Long,
  )
}
