package com.michaldrabik.common.errors

import com.michaldrabik.common.errors.ShowlyError.AccountLimitsError
import com.michaldrabik.common.errors.ShowlyError.CoroutineCancellation
import com.michaldrabik.common.errors.ShowlyError.ResourceNotFoundError
import com.michaldrabik.common.errors.ShowlyError.UnauthorizedError
import com.michaldrabik.common.errors.ShowlyError.UnknownError
import com.michaldrabik.common.errors.ShowlyError.UnknownHttpError
import com.michaldrabik.common.errors.ShowlyError.ValidationError
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException

object ErrorHelper {

  fun parse(error: Throwable): ShowlyError =
    when (error) {
      is ShowlyError -> {
        error
      }
      is HttpException -> {
        when (error.code()) {
          401 -> UnauthorizedError(error.message)
          404 -> ResourceNotFoundError
          429 -> AccountLimitsError
          400 -> ValidationError
          else -> UnknownHttpError(error.message)
        }
      }
      is CancellationException -> {
        CoroutineCancellation
      }
      else -> {
        UnknownError(error.message)
      }
    }
}
