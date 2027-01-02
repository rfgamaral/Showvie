package com.michaldrabik.ui_profile.cases

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common_test.MainDispatcherRule
import com.michaldrabik.common_test.UnconfinedCoroutineDispatchers
import com.michaldrabik.data_remote.mdblist.MdbListApi
import com.michaldrabik.data_remote.mdblist.MdbListSession
import com.michaldrabik.data_remote.mdblist.model.Profile
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ProfileMdbListCaseTest {

  @get:Rule
  val mainDispatcherRule = MainDispatcherRule()

  private var saved: String? = null
  private val api = mockk<MdbListApi>()
  private val session = mockk<MdbListSession>(relaxed = true) {
    every { savedProfile } answers { saved }
    every { saveProfile("user", any()) } answers { saved = secondArg() }
  }
  private val case by lazy {
    ProfileMdbListCase(
      dispatchers = UnconfinedCoroutineDispatchers(),
      api = api,
      session = session,
      moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
    )
  }

  @Test
  fun `Should show the saved profile until a new one arrives and keep it when the request fails`() =
    runTest {
      val first = profile(followers = 1)
      val second = profile(followers = 2)
      coEvery { api.fetchProfile("user") } returns first andThen second andThenThrows IOException()

      assertThat(case.loadProfile("user").toList()).containsExactly(null, first).inOrder()
      assertThat(case.loadProfile("user").toList()).containsExactly(first, second).inOrder()
      assertThat(case.loadProfile("user").toList()).containsExactly(second)
    }

  @Test
  fun `Should request a new profile when the saved one cannot be read`() =
    runTest {
      val profile = profile(followers = 1)
      saved = "{}"
      coEvery { api.fetchProfile("user") } returns profile

      assertThat(case.loadProfile("user").toList()).containsExactly(null, profile).inOrder()
    }

  private fun profile(followers: Int) =
    Profile(
      user = Profile.User("user", followers, null, "2026-01-01"),
      background = Profile.Background("pinned", "https://example.com/image.jpg"),
    )
}
