package xyz.myben.wallet.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import xyz.myben.wallet.data.repository.WalletRepository

class OnboardingViewModel(
    private val walletRepository: WalletRepository
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun createPasskeyWallet(userName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            walletRepository.createAndDeployWallet(userName)
                .onSuccess { onSuccess() }
                .onFailure { e -> _errorMessage.value = e.message ?: "Deployment failed" }
            _isLoading.value = false
        }
    }

    fun connectPasskeyWallet(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            walletRepository.connectWallet()
                .onSuccess { onSuccess() }
                .onFailure { e -> _errorMessage.value = e.message ?: "Connection failed" }
            _isLoading.value = false
        }
    }
}