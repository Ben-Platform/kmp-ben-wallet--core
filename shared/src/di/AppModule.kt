package xyz.myben.wallet.core.di

import com.soneso.stellar.sdk.smartaccount.oz.OZSmartAccountConfig
import com.soneso.stellar.sdk.smartaccount.oz.OZSmartAccountKit
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import xyz.myben.wallet.core.config.Config
import xyz.myben.wallet.core.stellar.StellarService
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.hal.AppInfoProvider
import xyz.myben.wallet.stellar.KaleFarmService
import xyz.myben.wallet.stellar.TokenService
import xyz.myben.wallet.ui.home.HomeViewModel
import xyz.myben.wallet.ui.kale.KaleFarmViewModel
import xyz.myben.wallet.ui.onboarding.OnboardingViewModel
import xyz.myben.wallet.ui.receive.ReceiveViewModel
import xyz.myben.wallet.ui.send.SendViewModel
import xyz.myben.wallet.ui.settings.AboutViewModel

expect val platformModule: Module

val DeployerKeyPairQualifier = named("deployer_keypair")

val commonModule = module {
    single { StellarService() }
    single {
        println("*** OZSmartAccountKit will be created")
        OZSmartAccountKit.create(
            config = OZSmartAccountConfig(
                rpcUrl = Config.RPC_URL,
                networkPassphrase = Config.NETWORK_PASSPHRASE,
                // relayer
                relayerUrl = Config.RELAYER_URL,
                deployerKeypair = get(DeployerKeyPairQualifier),
                accountWasmHash = Config.ACCOUNT_WASM_HASH,
                webauthnVerifierAddress = Config.WEBAUTHN_VERIFIER_ADDRESS,
                storage = get(),
                webauthnProvider = get()
            )
        )
    }
    single { TokenService( get()) }
    single { WalletRepository(get(), get()) }
    single { KaleFarmService(get()) }

    viewModelOf(::OnboardingViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::ReceiveViewModel)
    viewModelOf(::SendViewModel)
    viewModelOf(::KaleFarmViewModel)
    viewModelOf(::AboutViewModel)
}

fun initKoin(appDeclaration: KoinAppDeclaration = {}) = startKoin {
    appDeclaration()
    modules(commonModule, platformModule)
}
