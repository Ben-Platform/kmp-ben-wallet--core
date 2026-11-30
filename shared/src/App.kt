package xyz.myben.wallet

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.koin.compose.koinInject
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.data.repository.WalletSession
import xyz.myben.wallet.navigation.WalletRoute
import xyz.myben.wallet.ui.home.HomeScreen
import xyz.myben.wallet.ui.loading.LoadingScreen
import xyz.myben.wallet.ui.onboarding.OnboardingScreen
import xyz.myben.wallet.ui.receive.ReceiveScreen
import xyz.myben.wallet.ui.send.SendScreen

@Composable
fun App(
    walletRepository: WalletRepository = koinInject()
) {
    MaterialTheme {
        var isRestoring by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            walletRepository.restoreSession()
            isRestoring = false
        }

        if (isRestoring) {
            LoadingScreen()
            return@MaterialTheme
        }

        val navController = rememberNavController()
        val session by walletRepository.session.collectAsState()

        val startDestination: WalletRoute = remember {
            when (session) {
                is WalletSession.Connected -> WalletRoute.Home
                WalletSession.Disconnected -> WalletRoute.Onboarding
            }
        }

        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable<WalletRoute.Onboarding> {
                OnboardingScreen(
                    onWalletReady = {
                        navController.navigate(WalletRoute.Home) {
                            popUpTo(WalletRoute.Onboarding) { inclusive = true }
                        }
                    }
                )
            }

            composable<WalletRoute.Home> {
                HomeScreen(
                    onNavigateToSend = { navController.navigate(WalletRoute.Send) },
                    onNavigateToReceive = { navController.navigate(WalletRoute.Receive) },
                    onSignedOut = {
                        navController.navigate(WalletRoute.Onboarding) {
                            popUpTo(WalletRoute.Home) { inclusive = true }
                        }
                    }
                )
            }

            composable<WalletRoute.Send> {
                SendScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable<WalletRoute.Receive> {
                ReceiveScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
