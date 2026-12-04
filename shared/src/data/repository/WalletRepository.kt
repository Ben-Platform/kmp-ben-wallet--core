package xyz.myben.wallet.data.repository

import com.soneso.stellar.sdk.smartaccount.oz.ConnectWalletResult
import com.soneso.stellar.sdk.smartaccount.oz.OZSmartAccountKit
import com.soneso.stellar.sdk.smartaccount.oz.OZWalletOperations.ConnectWalletOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import xyz.myben.wallet.data.SupportedAsset
import xyz.myben.wallet.stellar.TokenService
import xyz.myben.wallet.util.normalizeDecimalAmount

sealed interface WalletSession {
    data object Disconnected : WalletSession
    data class Connected(val contractId: String) : WalletSession
}

data class WalletBalances(
    private val balances: Map<SupportedAsset, String> = emptyMap()
) {
    operator fun get(asset: SupportedAsset): String =
        balances[asset] ?: DEFAULT_BALANCE

    fun withBalance(asset: SupportedAsset, amount: String): WalletBalances =
        copy(balances = balances + (asset to amount))

    companion object {
        const val DEFAULT_BALANCE = "0.00"

        fun fromFetched(fetched: Map<SupportedAsset, String>): WalletBalances =
            WalletBalances(
                SupportedAsset.all.associateWith { asset ->
                    fetched[asset] ?: DEFAULT_BALANCE
                }
            )
    }

    fun amountAsDouble(asset: SupportedAsset): Double =
        this[asset].toDoubleOrNull() ?: 0.0

    fun formattedCode(asset: SupportedAsset): String =
        listOfNotNull(this[asset], asset.code).joinToString(" ")

    fun formattedSymbol(asset: SupportedAsset): String =
        listOfNotNull(this[asset], asset.symbol).joinToString(" ")
}

class WalletRepository(
    private val kit: OZSmartAccountKit,
    private val tokenService: TokenService
) {
    private val _session = MutableStateFlow(readCurrentSession())
    val session: StateFlow<WalletSession> = _session.asStateFlow()

    suspend fun restoreSession(): Result<String?> = runCatching {
        when (val result = kit.walletOperations.connectWallet(ConnectWalletOptions(prompt = false))) {
            is ConnectWalletResult.Connected -> {
                _session.value = WalletSession.Connected(result.contractId)
                result.contractId
            }
            else -> {
                _session.value = WalletSession.Disconnected
                null
            }
        }
    }

    private fun readCurrentSession(): WalletSession {
        val contractId = kit.contractId
        return if (kit.isConnected && !contractId.isNullOrBlank()) {
            WalletSession.Connected(contractId)
        } else {
            WalletSession.Disconnected
        }
    }

    suspend fun createAndDeployWallet(userName: String): Result<String> = runCatching {
        val createResult = kit.walletOperations.createWallet(userName, autoSubmit = true)
//        kit.walletOperations.deployPendingCredential(
//            credentialId = createResult.credentialId,
//            autoSubmit = true
//        )
        _session.value = WalletSession.Connected(createResult.contractId)
        createResult.contractId
    }

    suspend fun connectWallet(): Result<String> = runCatching {
        when (val result = kit.walletOperations.connectWallet(
            ConnectWalletOptions(prompt = true)
        )) {
            is ConnectWalletResult.Connected -> {
                _session.value = WalletSession.Connected(result.contractId)
                result.contractId
            }
            else -> {
                _session.value = readCurrentSession()
                error("No passkey wallet connected")
            }
        }
    }

    suspend fun disconnectWallet(): Result<Unit> = runCatching {
        kit.disconnect()
        _session.value = WalletSession.Disconnected
    }

    suspend fun getBalances(contractId: String): Result<WalletBalances> = runCatching {
        coroutineScope {
            val fetched = SupportedAsset.all
                .map { asset ->
                    asset to async {
                        tokenService.getBalance(contractId, asset.asset).getOrThrow()
                    }
                }
                .associate { (asset, deferred) ->
                    asset to deferred.await()
                }

            WalletBalances.fromFetched(fetched)
        }
    }

    suspend fun sendAsset(
        toAddress: String,
        supportedAsset: SupportedAsset,
        amount: String
    ): Result<String> {
        if (_session.value !is WalletSession.Connected) {
            return Result.failure(IllegalStateException("Wallet is not connected"))
        }

        return tokenService.transfer(
            toAddress = toAddress.trim(),
            asset = supportedAsset.asset,
            amount = normalizeDecimalAmount(amount)
        )
    }
}