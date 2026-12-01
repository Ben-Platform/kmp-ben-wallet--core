package xyz.myben.wallet.util

data class ParsedStellarQr(
    val address: String,
    val amount: String? = null,
    val assetCode: String? = null
)

fun parseStellarQrPayload(raw: String): ParsedStellarQr? {
    val trimmed = raw.trim()

    // Plain Stellar public key (G...) or Soroban contract ID (C...)
    if (trimmed.length == 56 && (trimmed.startsWith("G") || trimmed.startsWith("C"))) {
        return ParsedStellarQr(address = trimmed)
    }

    // SEP-7 URI (e.g., web+stellar:pay?destination=G...&amount=25.5&asset_code=USDC)
    if (trimmed.startsWith("web+stellar:pay?", ignoreCase = true)) {
        val query = trimmed.substringAfter("?")
        val params = query.split("&").associate { pair ->
            val key = pair.substringBefore("=")
            val value = pair.substringAfter("=", "")
            key to value
        }
        val destination = params["destination"]?.takeIf {
            it.length == 56 && (it.startsWith("G") || it.startsWith("C"))
        } ?: return null

        return ParsedStellarQr(
            address = destination,
            amount = params["amount"]?.takeIf { it.isNotBlank() },
            assetCode = params["asset_code"]?.takeIf { it.isNotBlank() }
        )
    }

    return null
}