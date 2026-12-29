package com.slabs.cardcircle.feature.identity

import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class IdentityResolutionTest {
    @Test fun returnsExistingServerCodeWithoutRepeating() = runBlocking {
        val existing = CardCircleId("CC-00000001")
        var calls = 0
        val result = resolveIdentity { calls++; UiState.Content(existing) }
        assertEquals(UiState.Content(existing), result)
        assertEquals(1, calls)
    }

    @Test fun onlyReturnsConfirmedCodeAfterConflict() = runBlocking {
        var calls = 0
        var confirmed: CardCircleId? = null
        val result = resolveIdentity {
            if (++calls == 1) UiState.Failure(AppError.ACCESS_DENIED)
            else { confirmed = it; UiState.Content(it) }
        }
        assertEquals(2, calls)
        assertEquals(UiState.Content(requireNotNull(confirmed)), result)
    }

    @Test fun persistentDenialHasBoundedRetries() = runBlocking {
        var calls = 0
        val denied = UiState.Failure(AppError.ACCESS_DENIED)
        assertEquals(denied, resolveIdentity { calls++; denied })
        assertEquals(3, calls)
    }

    @Test fun networkFailureNeverReturnsCandidate() = runBlocking {
        var calls = 0
        val offline = UiState.Failure(AppError.NETWORK_UNAVAILABLE)
        assertEquals(offline, resolveIdentity { calls++; offline })
        assertEquals(1, calls)
    }
}
