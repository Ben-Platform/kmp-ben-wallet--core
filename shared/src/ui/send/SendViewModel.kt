package xyz.myben.wallet.ui.send

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import xyz.myben.wallet.data.SupportedAsset
import xyz.myben.wallet.data.repository.WalletBalances
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.data.repository.WalletSession
import xyz.myben.wallet.util.parseStellarQrPayload

class SendViewModel(
    private val walletRepository: WalletRepository
) : ViewModel() {

    val availableAssets: List<SupportedAsset> = SupportedAsset.all
    private val _selectedAsset = MutableStateFlow<SupportedAsset>(SupportedAsset.XLM)
    val selectedAsset: StateFlow<SupportedAsset> = _selectedAsset.asStateFlow()

    private val _recipient = MutableStateFlow("")
    val recipient: StateFlow<String> = _recipient.asStateFlow()

    private val _amount = MutableStateFlow("")
    val amount: StateFlow<String> = _amount.asStateFlow()

    private val _balances = MutableStateFlow(WalletBalances())
    val balances: StateFlow<WalletBalances> = _balances.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _txHash = MutableStateFlow<String?>(null)
    val txHash: StateFlow<String?> = _txHash.asStateFlow()

    init {
        loadAvailableBalances()
    }

    private fun loadAvailableBalances() {
        val currentSession = walletRepository.session.value as? WalletSession.Connected ?: return
        viewModelScope.launch {
            walletRepository.getBalances(currentSession.contractId)
                .onSuccess { _balances.value = it }
        }
    }

    fun selectAsset(asset: SupportedAsset) {
        _selectedAsset.value = asset
        _errorMessage.value = null
    }

    fun onRecipientChange(value: String) {
        _recipient.value = value
        _errorMessage.value = null
    }

    fun onAmountChange(value: String) {
        val maxDecimals = _selectedAsset.value.decimals
        val decimals = value.substringAfter('.', "")

        // Allow digits and at most one decimal point
        if (
            value.count { it == '.' } <= 1 &&
            value.all { it.isDigit() || it == '.' } &&
            decimals.length <= maxDecimals
        ) {
            _amount.value = value
            _errorMessage.value = null
        }
    }

    fun useMaxAmount() {
        _amount.value = _balances.value[_selectedAsset.value]
        _errorMessage.value = null
    }

    fun send() {
        val to = _recipient.value.trim()
        val amt = _amount.value.trim()
        val asset = _selectedAsset.value

        if (to.length != 56 || (!to.startsWith("G") && !to.startsWith("C"))) {
            _errorMessage.value = "Enter a valid 56-character Stellar address (G... or C...)"
            return
        }

        val parsedAmount = amt.toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            _errorMessage.value = "Enter an amount greater than 0"
            return
        }

        val available = when (asset) {
            SupportedAsset.USDC -> _balances.value.usdc.toDoubleOrNull() ?: 0.0
            SupportedAsset.XLM -> _balances.value.xlm.toDoubleOrNull() ?: 0.0
            SupportedAsset.AQUA -> _balances.value.aqua.toDoubleOrNull() ?: 0.0
            SupportedAsset.EURC -> _balances.value.eurc.toDoubleOrNull() ?: 0.0
            SupportedAsset.KALE -> _balances.value.kale.toDoubleOrNull() ?: 0.0
        }
        if (parsedAmount > available) {
            _errorMessage.value = "Insufficient ${asset.symbol} balance ($available available)"
            return
        }

        viewModelScope.launch {
            _isSending.value = true
            _errorMessage.value = null
            walletRepository.sendAsset(toAddress = to, supportedAsset = asset, amount = amt)
                .onSuccess { hash -> _txHash.value = hash }
                .onFailure { e -> _errorMessage.value = e.message ?: "Transfer failed" }
            _isSending.value = false
        }
    }

    fun onQrScanned(rawPayload: String) {
        val parsed = parseStellarQrPayload(rawPayload)
        if (parsed == null) {
            _errorMessage.value = "Scanned QR is not a valid Stellar address (G... or C...)"
            return
        }

        _recipient.value = parsed.address
        parsed.amount?.let { onAmountChange(it) }
        parsed.assetCode?.let { code ->
            SupportedAsset.all.find { it.symbol.equals(code, ignoreCase = true) }
                ?.let { _selectedAsset.value = it }
        }
        _errorMessage.value = null
    }

    fun onScanError(message: String) {
        _errorMessage.value = message
    }
}