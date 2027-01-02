package com.michaldrabik.ui_profile.cases

import com.michaldrabik.common.dispatchers.CoroutineDispatchers
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.michaldrabik.ui_base.utilities.extensions.rethrowCancellation
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

class ProfileMdbListCase @Inject constructor(
  private val dispatchers: CoroutineDispatchers,
  private val api: MdbListApi,
  private val session: MdbListSession,
  private val moshi: Moshi,
) {

  fun loadProfile(username: String) =
    flow {
      val adapter = moshi.adapter(Profile::class.java)
      emit(runCatching { session.savedProfile?.let(adapter::fromJson) }.getOrNull())
      try {
        session.refreshProfile()
        val profile = api.fetchProfile(username)
        session.saveProfile(username, adapter.toJson(profile))
        emit(profile)
      } catch (error: Exception) {
        rethrowCancellation(error)
      }
    }.flowOn(dispatchers.IO)
}
