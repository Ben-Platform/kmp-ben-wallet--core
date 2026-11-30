package xyz.myben.wallet.core.stellar

import com.soneso.stellar.sdk.KeyPair
import com.soneso.stellar.sdk.horizon.HorizonServer

class StellarService(
    private val horizonUrl: String = "https://horizon-testnet.stellar.org"
) {
    suspend fun generateRandomAccountId(): String {
        val keyPair = KeyPair.random()

        return keyPair.getAccountId()
    }

    suspend fun fetchAccountBalances(accountId: String): Result<List<String>> = runCatching {
        val server = HorizonServer(horizonUrl)
        try {
            val account = server.accounts().account(accountId)
            account.balances.map { "${it.balance} ${it.assetCode ?: "XLM"}" }
        } finally {
            server.close()
        }
    }
}
