package com.repknot.data

import io.github.jan.supabase.auth.exception.TokenExpiredException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Task 097: only network failures keep the calm offline line; the rest say why. */
class UploadFailureTest {
    @Test fun networkFailuresAreOffline() {
        assertEquals(UploadFailure.OFFLINE, uploadFailure(UnknownHostException("no host")))
        assertEquals(UploadFailure.OFFLINE, uploadFailure(SocketTimeoutException("slow")))
        assertEquals(UploadFailure.OFFLINE, uploadFailure(RuntimeException("wrapped", IOException("reset"))))
        // Temporary server trouble keeps the calm line too (change review 5f01ded, finding 1).
        assertEquals(UploadFailure.OFFLINE, restFailure(408))
        assertEquals(UploadFailure.OFFLINE, restFailure(429))
        assertEquals(UploadFailure.OFFLINE, restFailure(503))
    }

    @Test fun signInProblemsAreAccountFailures() {
        assertEquals(UploadFailure.ACCOUNT, uploadFailure(SyncAccountException("Sign in to sync")))
        assertEquals(UploadFailure.ACCOUNT, uploadFailure(TokenExpiredException()))
        assertEquals(UploadFailure.ACCOUNT, restFailure(401))
        assertEquals(UploadFailure.ACCOUNT, restFailure(403))
    }

    @Test fun serverRefusalsAndTheRestSayWhy() {
        assertEquals(UploadFailure.REJECTED, restFailure(400))
        assertEquals(UploadFailure.REJECTED, restFailure(422))
        assertEquals(UploadFailure.OTHER, uploadFailure(IllegalStateException("Unexpected push status: odd")))
    }
}
