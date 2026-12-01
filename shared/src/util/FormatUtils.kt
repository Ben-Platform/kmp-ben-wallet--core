/**
 * Attribution: https://github.com/Ben-Platform/kmp-stellar-sdk/blob/main/smart-account-demo/shared/src/commonMain/kotlin/com/soneso/smartdemo/util/FormatUtils.kt
 */

package xyz.myben.wallet.util

import com.soneso.stellar.sdk.StrKey
import com.ionspin.kotlin.bignum.integer.BigInteger
import com.ionspin.kotlin.bignum.decimal.BigDecimal

fun isValidContractAddress(input: String): Boolean =
    input.isNotBlank() && StrKey.isValidContract(input)

fun truncateAddress(address: String, chars: Int = 4): String {
    if (address.length <= chars * 2 + 3) {
        return address
    }
    return "${address.take(chars)}...${address.takeLast(chars)}"
}

/**
* Normalizes user-entered decimal strings (e.g. ".5" -> "0.5", "5." -> "5")
* so they satisfy strict Stellar KMP SDK regex validation (`^[0-9]+(\.[0-9]+)?$`).
*/
fun normalizeDecimalAmount(rawAmount: String): String {
    val trimmed = rawAmount.trim()
    if (trimmed.isEmpty()) return ""
    val withLeadingZero = if (trimmed.startsWith(".")) "0$trimmed" else trimmed
    return withLeadingZero.removeSuffix(".")
}

fun formatStroopsAsXlm(stroops: Long): String {
    if (stroops == Long.MIN_VALUE) return "-922337203685.4775808"
    val negative = stroops < 0
    val absStroops = if (negative) -stroops else stroops
    val wholePart = absStroops / 10_000_000L
    val fractionalPart = absStroops % 10_000_000L
    val fractionalStr = fractionalPart.toString().padStart(7, '0').trimEnd('0').ifEmpty { "0" }
    val prefix = if (negative) "-" else ""
    return "$prefix$wholePart.$fractionalStr"
}

fun formatStroopsAsXlm(stroopsStr: String): String {
    val stroops = stroopsStr.toLongOrNull() ?: return "0.0"
    return formatStroopsAsXlm(stroops)
}

fun formatBaseUnitsAsDecimal(baseUnits: BigInteger, decimals: Int): String {
    if (decimals <= 0) {
        return baseUnits.toString()
    }
    val scale = BigInteger.parseString("1" + "0".repeat(decimals))
    val value = BigDecimal.fromBigInteger(baseUnits).divide(BigDecimal.fromBigInteger(scale))
    return value.toPlainString()
}

fun hexToByteArray(hex: String): ByteArray {
    require(hex.length % 2 == 0) { "Hex string must have even length" }
    return ByteArray(hex.length / 2) { i ->
        val index = i * 2
        hex.substring(index, index + 2).toInt(16).toByte()
    }
}

fun ByteArray.toHexString(): String {
    return joinToString("") { byte ->
        (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
    }
}