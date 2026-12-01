package xyz.myben.wallet.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import xyz.myben.wallet.data.repository.WalletBalances
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.data.repository.WalletSession

class HomeViewModel(
    private val walletRepository: WalletRepository
) : ViewModel() {

    val session: StateFlow<WalletSession> = walletRepository.session

    private val _balances = MutableStateFlow(WalletBalances())
    val balances: StateFlow<WalletBalances> = _balances.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun refreshBalances() {
        if (_isRefreshing.value) return

        val currentSession = session.value as? WalletSession.Connected ?: return
        viewModelScope.launch {
            _isRefreshing.value = true
            _errorMessage.value = null
            walletRepository.getBalances(currentSession.contractId)
                .onSuccess { _balances.value = it }
                .onFailure { e -> _errorMessage.value = e.message ?: "Failed to load balances" }
            _isRefreshing.value = false
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            walletRepository.disconnectWallet()
            onSignedOut()
        }
    }
}