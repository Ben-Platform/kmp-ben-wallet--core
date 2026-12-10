package xyz.myben.wallet.core.di

import android.content.Context
import com.soneso.stellar.sdk.KeyPair
import com.soneso.stellar.sdk.crypto.getSha256Crypto
import com.soneso.stellar.sdk.smartaccount.AndroidStorageAdapter
import com.soneso.stellar.sdk.smartaccount.AndroidWebAuthnProvider
import com.soneso.stellar.sdk.smartaccount.oz.StorageAdapter
import com.soneso.stellar.sdk.smartaccount.oz.WebAuthnProvider
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import xyz.myben.wallet.core.auth.AndroidActivityProvider
import xyz.myben.wallet.core.config.Config
import xyz.myben.wallet.hal.AndroidAppInfoProvider
import xyz.myben.wallet.hal.AppInfoProvider
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.AEADBadTagException

actual val platformModule = module {
    single { AndroidActivityProvider() }

    single<StorageAdapter> {
        val context = androidContext()

        try {
            AndroidStorageAdapter(context)
        } catch (e: Exception) {
            // Clear orphaned EncryptedSharedPreferences XML files after backup/Keystore mismatch
            // MW: while the SDK exposes error codes and in this case error code = 8002 (write fail)
            // we might want to be a bit more explicit since we know this error is caused by the keystore
            // Caused by: SmartAccountException [8002]: Failed to initialize encrypted storage: null
            // Caused by: javax.crypto.AEADBadTagException
            // Caused by: android.security.KeyStoreException: Signature/MAC verification failed
            clearCorruptedEncryptedStorage(context)
            AndroidStorageAdapter(context)
        }
    }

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

    single<AppInfoProvider> { AndroidAppInfoProvider(androidContext()) }
}

private fun clearCorruptedEncryptedStorage(context: Context) {
    // delete all SharedPreferences
    val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
    prefsDir.listFiles()?.forEach { file ->
        context.deleteSharedPreferences(file.nameWithoutExtension)
        file.delete()
    }

    // clear orphaned MasterKey entries in AndroidKeyStore
    try {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        keyStore.aliases().toList().forEach { alias ->
            keyStore.deleteEntry(alias)
        }
    } catch (_: Exception) {
        // check Tink restore
    }
}

// MW min api 33 = KeyStoreException
private fun Throwable.isOsKeystoreCorruption(): Boolean =
    generateSequence(this) { it.cause }.any { cause ->
        cause is AEADBadTagException || cause is GeneralSecurityException
    }