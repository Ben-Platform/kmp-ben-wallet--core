package xyz.myben.wallet.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import xyz.myben.wallet.data.repository.WalletSession
import xyz.myben.wallet.ui.components.BalancesCard
import xyz.myben.wallet.ui.components.BenActionTile
import xyz.myben.wallet.ui.components.BenDotSpinner
import xyz.myben.wallet.util.truncateAddress
import androidx.compose.material.icons.outlined.Settings

@Composable
fun HomeScreen(
    onNavigateToSend: () -> Unit,
    onNavigateToReceive: () -> Unit,
    onNavigateToKaleFarm: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val session by viewModel.session.collectAsState()
    val balances by viewModel.balances.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    // MW Fires when HomeScreen first enters composition AND every time SendScreen/ReceiveScreen pops back to it
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshBalances()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                ),
                title = {
                    Text(
                        text = "Ben Wallet",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    }
                    IconButton(onClick = { viewModel.signOut(onSignedOut) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Disconnect wallet"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            when (val currentSession = session) {
                is WalletSession.Connected -> {
                    val clipboardManager = LocalClipboardManager.current
                    val scope = rememberCoroutineScope()
                    var copied by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (copied) "Address Copied!" else "Account",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (copied) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = truncateAddress(currentSession.contractId, chars = 6),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(currentSession.contractId))
                                    copied = true
                                    scope.launch {
                                        delay(2000)
                                        copied = false
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy smart account address"
                                )
                            }

                            IconButton(
                                onClick = { viewModel.refreshBalances() },
                                enabled = !isRefreshing
                            ) {
                                if (isRefreshing) {
                                    BenDotSpinner(modifier = Modifier.size(20.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh balances"
                                    )
                                }
                            }
                        }
                    }

                    BalancesCard(
                        balances = balances,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        BenActionTile(
                            label = "Send",
                            icon = Icons.AutoMirrored.Filled.Send,
                            isPrimary = true,
                            onClick = onNavigateToSend
                        )

                        BenActionTile(
                            label = "Receive",
                            icon = Icons.Default.QrCode,
                            onClick = onNavigateToReceive
                        )

                        BenActionTile(
                            label = "Swap",
                            icon = Icons.Default.SwapHoriz,
                            enabled = false,
                            onClick = {}
                        )

                        BenActionTile(
                            label = "Farm",
                            icon = Icons.Default.Agriculture,
                            onClick = onNavigateToKaleFarm
                        )
                    }
                }

                WalletSession.Disconnected -> Unit
            }

            errorMessage?.let { error ->
                Text(
                    text = "Balance error: $error",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}