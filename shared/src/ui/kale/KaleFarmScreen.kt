package xyz.myben.wallet.ui.kale

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import xyz.myben.wallet.data.SupportedAsset
import xyz.myben.wallet.stellar.KaleFarmService
import xyz.myben.wallet.ui.components.BenDotSpinner
import xyz.myben.wallet.ui.components.BenTopAppBar
import xyz.myben.wallet.ui.theme.BenYellowAccent
import kotlin.math.roundToLong


fun formatHashRate(hps: Long): String {
    val units = listOf("H/s", "kH/s", "MH/s", "GH/s", "TH/s")
    var value = hps.toDouble()
    var unit = 0
    while (value >= 1000.0 && unit < units.lastIndex) {
        value /= 1000.0
        unit++
    }
    if (unit == 0) return "$hps H/s"
    val rounded = (value * 10).roundToLong() / 10.0   // one decimal place
    return "$rounded ${units[unit]}"
}

@Composable
fun KaleFarmScreen(
    onNavigateBack: () -> Unit,
    viewModel: KaleFarmViewModel = koinViewModel()
) {
    val balances by viewModel.balances.collectAsState()
    val chainState by viewModel.chainState.collectAsState()
    val stakeInput by viewModel.stakeInput.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val isMining by viewModel.isMining.collectAsState()
    val hashesPerSecond by viewModel.hashesPerSecond.collectAsState()
    val totalHashes by viewModel.totalHashes.collectAsState()
    val bestCandidate by viewModel.bestCandidate.collectAsState()
    val epochRemainingSeconds by viewModel.epochRemainingSeconds.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val phase = when (val state = chainState) {
        null -> FarmPhase.LOADING
        else -> when {
            state.currentPail == null -> FarmPhase.READY_TO_PLANT
            state.currentPail.zeros != null -> FarmPhase.WORK_SUBMITTED
            else -> FarmPhase.PLANTED_READY_TO_WORK
        }
    }

    val kaleBalanceDisplay = balances[SupportedAsset.KALE]

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            BenTopAppBar(
                title = "KALE Farm",
                onNavigateBack = onNavigateBack,
                backEnabled = !isSubmitting,
                actions = {
                    IconButton(
                        onClick = viewModel::refreshAll,
                        enabled = !isLoading && !isSubmitting
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Farm"
                        )
                    }
                }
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
            // 1. Block & Balance Overview Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // MW processors available
//                        Column {
//                            Text(
//                                text = "# Processors",
//                                style = MaterialTheme.typography.labelMedium,
//                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
//                            )
//                            Text(
//                                text = (Runtime.getRuntime().availableProcessors()).toString(),
//                                style = MaterialTheme.typography.headlineSmall,
//                                fontWeight = FontWeight.Bold,
//                                color = MaterialTheme.colorScheme.onPrimaryContainer
//                            )
//                        }

                        Column {
                            Text(
                                text = "Current Block",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                            Text(
                                text = chainState?.let { "#${it.currentBlockIndex}" } ?: "—",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "KALE Balance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                            Text(
                                text = "$kaleBalanceDisplay KALE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    val remaining = epochRemainingSeconds
                    if (remaining != null) {
                        val progress = (remaining.toFloat() / KaleFarmService.EPOCH_DURATION_SECONDS.toFloat())
                            .coerceIn(0f, 1f)
                        val mins = remaining / 60
                        val secs = (remaining % 60).toString().padStart(2, '0')

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (remaining > 0L) "Block closes in" else "Block ready to roll",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = if (remaining > 0L) "$mins:$secs" else "0:00",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = BenYellowAccent,
                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            }

            // 2. Harvestable Pails Banner (if any completed blocks are waiting)
            val harvestable = chainState?.harvestableBlocks.orEmpty()
            if (harvestable.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = BenYellowAccent.copy(alpha = 0.22f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Ready to Harvest (${harvestable.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Claim your KALE rewards and returned stake from finished blocks.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        harvestable.forEach { blockIdx ->
                            Button(
                                onClick = { viewModel.harvest(blockIdx) },
                                enabled = !isSubmitting,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Text("Harvest Block #$blockIdx")
                            }
                        }
                    }
                }
            }

            // 3. Active Step Card: Plant -> Work -> Wait for Harvest
            if (isLoading && chainState == null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BenDotSpinner()
                    Text(
                        text = "Loading your KALE farm…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                when (phase) {
                    FarmPhase.READY_TO_PLANT -> {
                        PlantSection(
                            stakeInput = stakeInput,
                            kaleBalance = kaleBalanceDisplay,
                            isSubmitting = isSubmitting,
                            onStakeChange = viewModel::onStakeInputChange,
                            onPresetSelect = viewModel::setStakePreset,
                            onPlant = viewModel::plant
                        )
                    }

                    FarmPhase.PLANTED_READY_TO_WORK -> {
                        val plantedStroops = chainState?.currentPail?.stakeStroops ?: 0L
                        val plantedKale = plantedStroops.toDouble() / KaleFarmService.STROOPS_PER_KALE

                        WorkSection(
                            plantedKale = plantedKale,
                            isMining = isMining,
                            isSubmitting = isSubmitting,
                            hashesPerSecond = hashesPerSecond,
                            totalHashes = totalHashes,
                            bestCandidate = bestCandidate,
                            onToggleMining = viewModel::toggleMining,
                            onSubmitWork = viewModel::submitBestWork
                        )
                    }

                    FarmPhase.WORK_SUBMITTED -> {
                        val pail = chainState?.currentPail
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Work Submitted for Block #${chainState?.currentBlockIndex}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Leading zeros: ${pail?.zeros ?: 0} • Gap: ${pail?.gap ?: 0} ledgers",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Once this block finishes and the next block opens, your Harvest button will appear right above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    else -> Unit
                }
            }

            // 4. Status & Error Feedback
            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun PlantSection(
    stakeInput: String,
    kaleBalance: String,
    isSubmitting: Boolean,
    onStakeChange: (String) -> Unit,
    onPresetSelect: (String) -> Unit,
    onPlant: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Step 1: Plant KALE",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Enter how much KALE to stake in this block. You can also plant 0 KALE to farm for free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = stakeInput,
                onValueChange = onStakeChange,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Stake Amount (KALE)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("0", "10", "50").forEach { preset ->
                    FilterChip(
                        selected = stakeInput == preset,
                        onClick = { onPresetSelect(preset) },
                        enabled = !isSubmitting,
                        label = { Text("$preset KALE") }
                    )
                }
                if (kaleBalance != "0" && kaleBalance.isNotBlank()) {
                    FilterChip(
                        selected = stakeInput == kaleBalance,
                        onClick = { onPresetSelect(kaleBalance) },
                        enabled = !isSubmitting,
                        label = { Text("MAX") }
                    )
                }
            }

            Button(
                onClick = onPlant,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isSubmitting) {
                    BenDotSpinner(modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Planting…")
                } else {
                    Text("Plant KALE")
                }
            }
        }
    }
}

@Composable
private fun WorkSection(
    plantedKale: Double,
    isMining: Boolean,
    isSubmitting: Boolean,
    hashesPerSecond: Long,
    totalHashes: Long,
    bestCandidate: xyz.myben.wallet.stellar.KaleWorkCandidate?,
    onToggleMining: () -> Unit,
    onSubmitWork: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step 2: Proof-of-Work",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (isMining) {
                    BenDotSpinner(modifier = Modifier.size(22.dp))
                }
            }

            Text(
                text = "Planted: $plantedKale KALE. Mine Keccak-256 hashes to find leading zeros, then submit your best nonce before the block closes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Best Leading Zeros", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "${bestCandidate?.leadingZeros ?: 0u}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Hash Rate", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = formatHashRate(hashesPerSecond), // MW
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "$totalHashes total hashes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onToggleMining,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isMining) "Pause Mining" else "Start Mining")
            }

            Button(
                onClick = onSubmitWork,
                enabled = !isSubmitting && bestCandidate != null,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isSubmitting) {
                    BenDotSpinner(modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Submitting Work…")
                } else {
                    Text("Submit Work (${bestCandidate?.leadingZeros ?: 0u} Zeros)")
                }
            }
        }
    }
}