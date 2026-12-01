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
    val xlm: String = "0.00",
    val usdc: String = "0.00",
    val eurc: String = "0.00",
    val kale: String = "0.00",
    val aqua: String = "0.00"
) {
    operator fun get(asset: SupportedAsset): String = when (asset) {
        SupportedAsset.XLM -> xlm
        SupportedAsset.USDC -> usdc
        SupportedAsset.KALE -> kale
        SupportedAsset.AQUA -> aqua
        SupportedAsset.EURC -> eurc
    }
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
            val xlmDeferred = async { tokenService.getBalance(contractId, SupportedAsset.XLM.asset).getOrThrow() }
            val usdcDeferred = async { tokenService.getBalance(contractId, SupportedAsset.USDC.asset).getOrThrow() }
            val eurcDeferred = async { tokenService.getBalance(contractId, SupportedAsset.EURC.asset).getOrThrow() }
            val kaleDeferred = async { tokenService.getBalance(contractId, SupportedAsset.KALE.asset).getOrThrow() }
            val aquaDeferred = async { tokenService.getBalance(contractId,SupportedAsset.AQUA.asset).getOrThrow() }

            WalletBalances(
                xlm = xlmDeferred.await(),
                usdc = usdcDeferred.await(),
                eurc = eurcDeferred.await(),
                kale = kaleDeferred.await(),
                aqua = aquaDeferred.await()
            )
        }
    }

    suspend fun sendAsset(
        toAddress: String,
        supportedAsset: SupportedAsset,
        amount: String
    ): Result<String> {
        val currentSession = _session.value as? WalletSession.Connected
            ?: return Result.failure(IllegalStateException("Wallet is not connected"))

        return tokenService.transfer(
            toAddress = toAddress.trim(),
            asset = supportedAsset.asset,
            amount = normalizeDecimalAmount(amount)
        )
    }
}