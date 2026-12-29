package com.slabs.cardcircle.core.ui

import com.slabs.cardcircle.core.error.AppError

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Content<T>(val value: T) : UiState<T>
    data class Failure(val error: AppError) : UiState<Nothing>
}
