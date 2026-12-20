package com.repknot.data

import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.exception.InvalidJwtException
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.exception.SessionRequiredException
import io.github.jan.supabase.auth.exception.TokenExpiredException
import io.github.jan.supabase.exceptions.RestException
import java.io.IOException

/** Why an upload did not finish, in the few words the workout screen and Home show (task 097). */
enum class UploadFailure {
    /** No connection, a timeout, or a temporary server error (408, 429, 5xx): a later sync retries. */
    OFFLINE,
    /** Signed out, an expired sign-in, or a different account than the one this device is bound to. */
    ACCOUNT,
    /** The server answered and refused the request (a 4xx other than the above). */
    REJECTED,
    OTHER,
}

/** The device is signed out or bound to a different account, so a sync cannot run. */
class SyncAccountException(message: String) : IllegalStateException(message)

fun uploadFailure(error: Throwable): UploadFailure {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val rest = chain.firstNotNullOfOrNull { it as? RestException }?.let { restFailure(it.statusCode) }
    return when {
        // Supabase's request failures and Ktor's timeouts are IOExceptions.
        chain.any { it is IOException } || rest == UploadFailure.OFFLINE -> UploadFailure.OFFLINE
        chain.any { it is SyncAccountException || it is AuthRestException || it is TokenExpiredException ||
            it is SessionRequiredException || it is NoSessionFoundException || it is InvalidJwtException } -> UploadFailure.ACCOUNT
        else -> rest ?: UploadFailure.OTHER
    }
}

internal fun restFailure(status: Int): UploadFailure = when {
    status == 401 || status == 403 -> UploadFailure.ACCOUNT
    status == 408 || status == 429 || status >= 500 -> UploadFailure.OFFLINE
    else -> UploadFailure.REJECTED
}
