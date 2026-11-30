package xyz.myben.wallet.core.di

import com.soneso.stellar.sdk.KeyPair
import com.soneso.stellar.sdk.crypto.getSha256Crypto
import com.soneso.stellar.sdk.smartaccount.AndroidStorageAdapter
import com.soneso.stellar.sdk.smartaccount.AndroidWebAuthnProvider
import com.soneso.stellar.sdk.smartaccount.oz.StorageAdapter
import com.soneso.stellar.sdk.smartaccount.oz.WebAuthnProvider
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import xyz.myben.wallet.core.auth.AndroidActivityProvider
import org.koin.dsl.module
import xyz.myben.wallet.core.config.Config

actual val platformModule = module {
    single { AndroidActivityProvider() }

    single<StorageAdapter> { AndroidStorageAdapter(androidContext()) }

    factory<WebAuthnProvider> {
        AndroidWebAuthnProvider(
            context = get<AndroidActivityProvider>().requireActivity(),
            rpId = Config.RP_ID,
            rpName = Config.RP_NAME,
        )
    }

    single<KeyPair>(DeployerKeyPairQualifier) {
        runBlocking {
            val seedHash = getSha256Crypto().hash(Config.DEPLOYER_SEED.encodeToByteArray())
            KeyPair.fromSecretSeed(seedHash).also {
                println("*** Ben Deployer: ${it.getAccountId()}")
                println("*** ${it.getSecretSeed()}")
            }
        }
    }
}
