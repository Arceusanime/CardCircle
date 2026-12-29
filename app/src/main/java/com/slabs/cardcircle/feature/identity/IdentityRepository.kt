package com.slabs.cardcircle.feature.identity

import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import kotlinx.coroutines.flow.Flow

internal interface IdentityRepository {
    val accounts: Flow<String?>
    suspend fun resolve(uid: String): UiState<CardCircleId>
}

// Reservations are private. A rejected write can mean a collision or a policy
// denial. Bound retries and never show a candidate without a successful commit.
internal suspend fun resolveIdentity(
    attempt: suspend (CardCircleId) -> UiState<CardCircleId>
): UiState<CardCircleId> {
    repeat(3) {
        val result = attempt(CardCircleId.candidate())
        if (result !is UiState.Failure || result.error != AppError.ACCESS_DENIED) return result
    }
    return UiState.Failure(AppError.ACCESS_DENIED)
}
