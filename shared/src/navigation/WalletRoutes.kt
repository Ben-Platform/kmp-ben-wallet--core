package xyz.myben.wallet.navigation

import kotlinx.serialization.Serializable

sealed interface WalletRoute {
    @Serializable
    data object Onboarding : WalletRoute

    @Serializable
    data object Home : WalletRoute

    @Serializable
    data object Receive : WalletRoute

    @Serializable
    data object Send : WalletRoute

    @Serializable
    data object KaleFarm : WalletRoute

    @Serializable
    data object SettingsRoute

    @Serializable
    data object AboutRoute
}
