package com.slabs.cardcircle.feature.identity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slabs.cardcircle.core.ui.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class IdentityViewModel @Inject constructor(repository: IdentityRepository) : ViewModel() {
    private val current = MutableStateFlow<UiState<CardCircleId>>(UiState.Loading)
    val state = current.asStateFlow()
    private val retries = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            repository.accounts.combine(retries) { uid, _ -> uid }.collectLatest { uid ->
                current.value = UiState.Loading
                if (uid != null) current.value = repository.resolve(uid)
            }
        }
    }

    fun retry() {
        if (current.value is UiState.Failure) {
            current.value = UiState.Loading
            retries.value++
        }
    }
}
