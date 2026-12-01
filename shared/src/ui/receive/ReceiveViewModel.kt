package xyz.myben.wallet.ui.receive

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.data.repository.WalletSession

class ReceiveViewModel(
    walletRepository: WalletRepository
) : ViewModel() {
    val session: StateFlow<WalletSession> = walletRepository.session
}