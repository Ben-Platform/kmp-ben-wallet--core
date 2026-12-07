package xyz.myben.wallet.ui.send

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import xyz.myben.wallet.core.config.Config
import xyz.myben.wallet.data.SupportedAsset
import xyz.myben.wallet.ui.components.BenDotSpinner
import xyz.myben.wallet.ui.components.BenTopAppBar
import xyz.myben.wallet.ui.components.rememberQrScannerLauncher
import xyz.myben.wallet.util.truncateAddress
import java.lang.System.console

@Composable
fun SendScreen(
    onNavigateBack: () -> Unit,
    viewModel: SendViewModel = koinViewModel()
) {
    val selectedAsset by viewModel.selectedAsset.collectAsState()
    val recipient by viewModel.recipient.collectAsState()
    val amount by viewModel.amount.collectAsState()
    val balances by viewModel.balances.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val txHash by viewModel.txHash.collectAsState()

    val clipboardManager = LocalClipboardManager.current

    val launchQrScanner = rememberQrScannerLauncher(
        onResult = viewModel::onQrScanned,
        onError = viewModel::onScanError
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            BenTopAppBar(
                title = "Send",
                onNavigateBack = onNavigateBack,
                backEnabled = !isSending
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            val completedHash = txHash
            if (completedHash != null) {
                TransferSuccessCard(
                    txHash = completedHash,
                    amount = amount,
                    asset = selectedAsset,
                    recipient = recipient,
                    onDone = onNavigateBack
                )
                return@Column
            }

            // Asset Selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SupportedAsset.all.forEachIndexed { index, asset ->
                    SegmentedButton(
                        selected = selectedAsset == asset,
                        onClick = { viewModel.selectAsset(asset) },
                        enabled = !isSending,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = SupportedAsset.all.size
                        )
                    ) {
                        Text(asset.code)
                    }
                }
            }

            val availableBalance = when (selectedAsset) {
                SupportedAsset.XLM -> balances.formattedCode(SupportedAsset.XLM)
                SupportedAsset.USDC -> balances.formattedCode(SupportedAsset.USDC)
                SupportedAsset.AQUA -> balances.formattedCode(SupportedAsset.AQUA)
                SupportedAsset.EURC -> balances.formattedCode(SupportedAsset.EURC)
                SupportedAsset.KALE -> balances.formattedCode(SupportedAsset.KALE)
            }

            // Recipient Address Input with Paste Button
            OutlinedTextField(
                value = recipient,
                onValueChange = viewModel::onRecipientChange,
                label = { Text("Recipient Address (G... or C...)") },
                singleLine = true,
                enabled = !isSending,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    Row {
                        IconButton(
                            onClick = launchQrScanner,
                            enabled = !isSending
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "Scan QR code"
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.getText()?.text?.let { pasted ->
                                    viewModel.onRecipientChange(pasted.trim())
                                }
                            },
                            enabled = !isSending
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Paste address"
                            )
                        }
                    }
                }
            )

            // Amount Input with Max Button
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = viewModel::onAmountChange,
                    label = { Text("Amount (${selectedAsset.code})") },
                    singleLine = true,
                    enabled = !isSending,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        TextButton(
                            onClick = viewModel::useMaxAmount,
                            enabled = !isSending
                        ) {
                            Text("MAX")
                        }
                    }
                )
                Text(
                    text = "Available: $availableBalance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Fee Sponsorship Note
            Text(
                text = "Network fee: Sponsored! (Ben covers you)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            if (isSending) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BenDotSpinner(modifier = Modifier.size(48.dp))
                    Text(
                        text = "Approve with your passkey...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Button(
                    onClick = viewModel::send,
                    enabled = recipient.isNotBlank() && amount.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Approve and Send ${selectedAsset.code}")
                }
            }

            errorMessage?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun TransferSuccessCard(
    txHash: String,
    amount: String,
    asset: SupportedAsset,
    recipient: String,
    onDone: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    //
    val uriHandler = LocalUriHandler.current
    var openError by remember { mutableStateOf(false) }

    val explorerUrl = remember(txHash) {
        "${Config.STELLAR_EXPERT_MAINNET_TX_BASE}/${txHash.trim()}"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )

            Text(
                text = "Sent $amount ${asset.code}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "To ${truncateAddress(recipient, chars = 6)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Tx Hash: ${truncateAddress(txHash, chars = 8)}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )

            OutlinedButton(
                onClick = {
                    openError = false
//                    println("[TransferSuccessCard] Opening URI: '$explorerUrl' (handler=${uriHandler::class.simpleName})")

                    runCatching { uriHandler.openUri(explorerUrl) }
                        .onFailure { openError = true }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("View on Stellar Expert")
            }

            if (openError) {
                Text(
                    text = "Could not open browser. Copy the hash below to inspect manually.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            OutlinedButton(
                onClick = {
                    clipboardManager.setText(AnnotatedString(txHash))
                    copied = true
                    scope.launch {
                        delay(2000)
                        copied = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (copied) "Hash Copied!" else "Copy Transaction Hash")
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back to Wallet")
            }
        }
    }
}