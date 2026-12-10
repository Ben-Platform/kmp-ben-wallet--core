package xyz.myben.wallet

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.koin.compose.koinInject
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.data.repository.WalletSession
import xyz.myben.wallet.navigation.WalletRoute
import xyz.myben.wallet.ui.home.HomeScreen
import xyz.myben.wallet.ui.kale.KaleFarmScreen
import xyz.myben.wallet.ui.loading.LoadingScreen
import xyz.myben.wallet.ui.onboarding.OnboardingScreen
import xyz.myben.wallet.ui.receive.ReceiveScreen
import xyz.myben.wallet.ui.send.SendScreen
import xyz.myben.wallet.ui.settings.AboutScreen
import xyz.myben.wallet.ui.settings.SettingsScreen
import xyz.myben.wallet.ui.theme.BenTheme

private const val NAV_ANIM_DURATION = 260

@Composable
fun App(
    walletRepository: WalletRepository = koinInject()
) {
    BenTheme {
        var isRestoring by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            walletRepository.restoreSession()
            isRestoring = false
        }

        if (isRestoring) {
            LoadingScreen()
            return@BenTheme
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
            startDestination = startDestination,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(NAV_ANIM_DURATION)
                ) + fadeIn(animationSpec = tween(NAV_ANIM_DURATION))
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(NAV_ANIM_DURATION),
                    targetOffset = { fullOffset -> fullOffset / 4 } // subtle parallax
                ) + fadeOut(animationSpec = tween(NAV_ANIM_DURATION))
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(NAV_ANIM_DURATION),
                    initialOffset = { fullOffset -> fullOffset / 4 }
                ) + fadeIn(animationSpec = tween(NAV_ANIM_DURATION))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(NAV_ANIM_DURATION)
                ) + fadeOut(animationSpec = tween(NAV_ANIM_DURATION))
            },
            // Match predictive system back gesture to the same slide + fade pop
            predictivePopEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(NAV_ANIM_DURATION),
                    initialOffset = { fullOffset -> fullOffset / 4 }
                ) + fadeIn(animationSpec = tween(NAV_ANIM_DURATION))
            },
            predictivePopExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(NAV_ANIM_DURATION)
                ) + fadeOut(animationSpec = tween(NAV_ANIM_DURATION))
            }
        ) {
            composable<WalletRoute.Onboarding> {
                OnboardingScreen(
                    onAuthenticated = {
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
                    onNavigateToKaleFarm = { navController.navigate(WalletRoute.KaleFarm) },
                    onNavigateToSettings = { navController.navigate(WalletRoute.SettingsRoute) },
                    onSignedOut = {
                        navController.navigate(WalletRoute.Onboarding) {
                            popUpTo(WalletRoute.Home) { inclusive = true }
                        }
                    }
                )
            }

            composable<WalletRoute.Send> {
                SendScreen(
                    onNavigateBack = {
                        if (navController.previousBackStackEntry != null) {
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable<WalletRoute.Receive> {
                ReceiveScreen(
                    onNavigateBack = {
                        if (navController.previousBackStackEntry != null) {
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable<WalletRoute.KaleFarm> {
                KaleFarmScreen(
                    onNavigateBack = {
                        if (navController.previousBackStackEntry != null)
                            navController.popBackStack()
                    }
                )
            }

            composable<WalletRoute.SettingsRoute> {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToAbout = { navController.navigate(WalletRoute.AboutRoute) }
                )
            }

            composable<WalletRoute.AboutRoute> {
                AboutScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
