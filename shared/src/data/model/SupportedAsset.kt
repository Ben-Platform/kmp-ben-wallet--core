package xyz.myben.wallet.data

import com.soneso.stellar.sdk.Asset
import com.soneso.stellar.sdk.AssetTypeNative
import com.soneso.stellar.sdk.Network

sealed interface SupportedAsset {
    val symbol: String
    val name: String
    val decimals: Int
    val asset: Asset
    // MW optimize if we care only for one network, mainnet
    // MW we could just add the mainnet contract id in here
    // val contractId: String

    data object XLM : SupportedAsset {
        override val symbol: String = "XLM"
        override val name: String = "Lumens"
        override val decimals: Int = 7
        override val asset: Asset = AssetTypeNative
    }

    data object KALE : SupportedAsset {
        override val symbol: String = "KALE"
        override val name: String = "KALE"
        override val decimals: Int = 7
        override val asset: Asset = Asset.createNonNativeAsset(
            code = "KALE",
            issuer = "GBDVX4VELCDSQ54KQJYTNHXAHFLBCA77ZY2USQBM4CSHTTV7DME7KALE"
        )
    }

    data object USDC : SupportedAsset {
        override val symbol: String = "USDC"
        override val name: String = "USD"
        override val decimals: Int = 7
        override val asset: Asset = Asset.createNonNativeAsset(
            code = "USDC",
            issuer = "GA5ZSEJYB37JRC5AVCIA5MOP4RHTM335X2KGX3IHOJAPP5RE34K4KZVN"
        )
    }

    data object EURC : SupportedAsset {
        override val symbol: String = "EURC"
        override val name: String = "EURO"
        override val decimals: Int = 7
        override val asset: Asset = Asset.createNonNativeAsset(
            code = "EURC",
            issuer = "GDHU6WRG4IEQXM5NZ4BMPKOXHW76MZM4Y2IEMFDVXBSDP6SJY4ITNPP2"
        )
    }

    data object AQUA : SupportedAsset {
        override val symbol: String = "AQUA"
        override val name: String = "AQUA"
        override val decimals: Int = 7
        override val asset: Asset = Asset.createNonNativeAsset(
            code = "AQUA",
            issuer = "GBNZILSTVQZ4R7IKQDGHYGY2QXL5QOFJYQMXPKWRRM5PAV7Y4M67AQUA"
        )
    }

    companion object {
        val all: List<SupportedAsset>
            get() = listOf(XLM, KALE, USDC, EURC, AQUA)
    }
}