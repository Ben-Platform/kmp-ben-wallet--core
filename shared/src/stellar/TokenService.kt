package xyz.myben.wallet.stellar

import com.soneso.stellar.sdk.Asset
import com.soneso.stellar.sdk.AssetTypeNative
import com.soneso.stellar.sdk.Network
import com.soneso.stellar.sdk.rpc.SorobanServer
import com.soneso.stellar.sdk.smartaccount.oz.OZSmartAccountKit
import xyz.myben.wallet.util.formatStroopsAsXlm


class TokenService(
    private val kit: OZSmartAccountKit
) {
    suspend fun getBalance(
        contractId: String,
        asset: Asset = AssetTypeNative
    ): Result<String> = runCatching {
        SorobanServer(kit.config.rpcUrl).use { server ->
            val result = server.getSACBalance(
                contractId,
                asset,
                Network(kit.config.networkPassphrase)
            )

            result.balanceEntry?.let { entry ->
                formatStroopsAsXlm(entry.amount)
            } ?: "0.0"
        }
    }

    suspend fun transfer(
        toAddress: String,
        asset: Asset,
        amount: String
    ): Result<String> = runCatching {
        val result = kit.transactionOperations.transfer(
            tokenContract = asset.getContractId(Network.PUBLIC),
            recipient = toAddress,
            amount = amount,
            decimals = 7, // Skips the extra on-chain decimals() simulation round-trip
        )


        require(result.success) {
            result.error ?: "Relayer failed to submit transfer"
        }

        result.hash ?: error("Transaction succeeded without a returned hash")
    }
}