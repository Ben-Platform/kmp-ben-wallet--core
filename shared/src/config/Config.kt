package xyz.myben.wallet.core.config

object Config {
    // Mainnet settings
    // Network related
    const val RPC_URL = "https://rpc.lightsail.network/"
    const val NETWORK_PASSPHRASE = "Public Global Stellar Network ; September 2015"

    // Smart Accounts 0.8
    const val DEPLOYER_SEED = Secrets.DEPLOYER_SEED
    const val ACCOUNT_WASM_HASH = "c514d35ea67eaea9bfc1fb3327854c0c06111bc1ddebd4fe217c504c1004b9e1"

    // WebAuthn (secp256r1) signature verifier contract
    const val WEBAUTHN_VERIFIER_ADDRESS = "CB7HENHJ7NF34I5FFXQK7D5I3WWQRGB5O5XO77D3NXMT7LM7LOKRQ5YR"

    // Ed25519 signature verifier contract
    const val ED25519_VERIFIER_ADDRESS = "CBOOZV2BK5OETGL4Q4KGEBESPRLJFN7DOFWDT7OZGLD7EQEZUVOWUEMC"

    // KALE-related
    // Contract [KaleFail - Tractor] CBGSBKYMYO6OMGHQXXNOBRGVUDFUDVC2XLC3SXON5R2SNXILR7XCKKY3
    // Contract [Kale] CDL74RF5BLYR2YBLCCI7F5FB6TPSCLKEJUBSD2RSVWZ4YHF3VMFAIGWA
    const val KALE_FARM_CONTRACT_ID = "CDL74RF5BLYR2YBLCCI7F5FB6TPSCLKEJUBSD2RSVWZ4YHF3VMFAIGWA"

    // Network services
    // Relayer, OZ relayer | Blockdaemon
    const val RELAYER_URL = "https://relayer-proxy.myben.xyz"
    // Indexer Lookup, Passkey kit
    const val DEFAULT_INDEXER_URL = ""

    // Webauthn
    const val RP_ID = "auth.myben.xyz"
    const val RP_NAME = "Ben Wallet"

    // Stellar Explorer
    const val STELLAR_EXPERT_MAINNET_TX_BASE = "https://stellar.expert/explorer/public/tx"
    // docs, help, etc
    const val GITBOOK_URL = "https://myben.gitbook.io/"
    const val GITHUB_URL = "https://github.com/Ben-Platform/kmp-ben-wallet--core"
}

data class PolicyInfo(
    val type: String,
    val name: String,
    val description: String,
    val address: String
)

// OZ v0.8.0 policy contracts
val KNOWN_POLICIES = listOf(
    PolicyInfo(
        type = "threshold",
        name = "Threshold (M-of-N)",
        description = "Requires M signatures out of N total signers",
        address = ""
    ),
    PolicyInfo(
        type = "spending_limit",
        name = "Spending Limit",
        description = "Limits spending to a maximum amount per time period",
        address = ""
    ),
    PolicyInfo(
        type = "weighted_threshold",
        name = "Weighted Threshold",
        description = "Requires minimum total weight from signers with different voting weights",
        address = ""
    )
)