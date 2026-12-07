package xyz.myben.wallet.ui.kale

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import xyz.myben.wallet.data.SupportedAsset
import xyz.myben.wallet.data.repository.WalletBalances
import xyz.myben.wallet.data.repository.WalletRepository
import xyz.myben.wallet.data.repository.WalletSession
import xyz.myben.wallet.stellar.KaleFarmChainState
import xyz.myben.wallet.stellar.KaleFarmService
import xyz.myben.wallet.stellar.KaleWorkCandidate
import xyz.myben.wallet.util.normalizeDecimalAmount
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToLong
import kotlin.time.Clock

enum class FarmPhase {
    LOADING,
    READY_TO_PLANT,
    PLANTED_READY_TO_WORK,
    WORK_SUBMITTED,
    DISCONNECTED
}

class KaleFarmViewModel(
    private val walletRepository: WalletRepository,
    private val kaleFarmService: KaleFarmService
) : ViewModel() {

    private val _balances = MutableStateFlow(WalletBalances())
    val balances: StateFlow<WalletBalances> = _balances.asStateFlow()

    private val _chainState = MutableStateFlow<KaleFarmChainState?>(null)
    val chainState: StateFlow<KaleFarmChainState?> = _chainState.asStateFlow()

    private val _stakeInput = MutableStateFlow("0")
    val stakeInput: StateFlow<String> = _stakeInput.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _isMining = MutableStateFlow(false)
    val isMining: StateFlow<Boolean> = _isMining.asStateFlow()

    private val _hashesPerSecond = MutableStateFlow(0L)
    val hashesPerSecond: StateFlow<Long> = _hashesPerSecond.asStateFlow()

    private val _totalHashes = MutableStateFlow(0L)
    val totalHashes: StateFlow<Long> = _totalHashes.asStateFlow()

    private val _bestCandidate = MutableStateFlow<KaleWorkCandidate?>(null)
    val bestCandidate: StateFlow<KaleWorkCandidate?> = _bestCandidate.asStateFlow()

    private val _epochRemainingSeconds = MutableStateFlow<Long?>(null)
    val epochRemainingSeconds: StateFlow<Long?> = _epochRemainingSeconds.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var miningJob: Job? = null
    private var timerJob: Job? = null

    init {
        refreshAll()
        startEpochTicker()
    }

    fun refreshAll() {
        val session = walletRepository.session.value as? WalletSession.Connected
        if (session == null) {
            _isLoading.value = false
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            walletRepository.getBalances(session.contractId)
                .onSuccess { _balances.value = it }

            kaleFarmService.fetchFarmState(session.contractId)
                .onSuccess { state ->
                    val previousBlock = _chainState.value?.currentBlockIndex
                    _chainState.value = state
                    updateRemainingSeconds(state)

                    // Reset candidate if a new block started
                    if (previousBlock != null && previousBlock != state.currentBlockIndex) {
                        stopMining()
                        _bestCandidate.value = null
                        _totalHashes.value = 0L
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Failed to load KALE farm state"
                }

            _isLoading.value = false
        }
    }

    private var isPollingNextBlock = false

    private fun pollForNextBlock() {
        val session = walletRepository.session.value as? WalletSession.Connected ?: return
        if (isPollingNextBlock || _isLoading.value || _isSubmitting.value) return

        viewModelScope.launch {
            isPollingNextBlock = true
            try {
                kaleFarmService.fetchFarmState(session.contractId)
                    .onSuccess { state ->
                        val previousBlock = _chainState.value?.currentBlockIndex
                        _chainState.value = state
                        updateRemainingSeconds(state)

                        if (previousBlock != null && previousBlock != state.currentBlockIndex) {
                            stopMining()
                            _bestCandidate.value = null
                            _totalHashes.value = 0L
                            walletRepository.getBalances(session.contractId)
                                .onSuccess { _balances.value = it }
                        }
                    }
            } finally {
                isPollingNextBlock = false
            }
        }
    }

    fun onStakeInputChange(value: String) {
        val maxDecimals = SupportedAsset.KALE.decimals
        val decimals = value.substringAfter('.', "")
        if (
            value.count { it == '.' } <= 1 &&
            value.all { it.isDigit() || it == '.' } &&
            decimals.length <= maxDecimals
        ) {
            _stakeInput.value = value
            _errorMessage.value = null
        }
    }

    fun setStakePreset(amount: String) {
        _stakeInput.value = amount
        _errorMessage.value = null
    }

    fun currentPhase(): FarmPhase {
        if (walletRepository.session.value !is WalletSession.Connected) return FarmPhase.DISCONNECTED
        val state = _chainState.value ?: return FarmPhase.LOADING
        val pail = state.currentPail ?: return FarmPhase.READY_TO_PLANT
        return if (pail.zeros != null) {
            FarmPhase.WORK_SUBMITTED
        } else {
            FarmPhase.PLANTED_READY_TO_WORK
        }
    }

    fun plant() {
        val session = walletRepository.session.value as? WalletSession.Connected ?: return
        val normalized = normalizeDecimalAmount(_stakeInput.value).ifEmpty { "0" }
        val amountDouble = normalized.toDoubleOrNull()
        if (amountDouble == null || amountDouble < 0.0) {
            _errorMessage.value = "Enter a valid KALE stake amount (0 or more)"
            return
        }

        val stroops = (amountDouble * KaleFarmService.STROOPS_PER_KALE).roundToLong()

        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            _statusMessage.value = null

            kaleFarmService.plant(session.contractId, stroops)
                .onSuccess { hash ->
                    _statusMessage.value = "Planted! Tx: ${hash.take(8)}…"
                    refreshAll()
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Plant failed"
                }

            _isSubmitting.value = false
        }
    }

    fun toggleMining() {
        if (_isMining.value) {
            stopMining()
        } else {
            startMining()
        }
    }

    fun startMining() {
        val session = walletRepository.session.value as? WalletSession.Connected ?: return
        val block = _chainState.value?.currentBlock ?: run {
            _errorMessage.value = "Current block entropy unavailable. Try refreshing."
            return
        }

        if (_isMining.value) return
        _isMining.value = true
        _errorMessage.value = null
        _hashesPerSecond.value = 0L
        _totalHashes.value = 0L

        val previous = miningJob
        miningJob = viewModelScope.launch {
            val self = coroutineContext[Job]
            previous?.cancelAndJoin() // old run must fully finish before this one touches state
            try {
                kaleFarmService.mineWork(
                    blockIndex = block.index,
                    entropy = block.entropy,
                    farmerContractAddress = session.contractId,
                    initialBestZeros = _bestCandidate.value?.leadingZeros ?: 0u,
                    onNewBest = { candidate ->
                        val currentBest = _bestCandidate.value?.leadingZeros ?: 0u
                        if (isActive && candidate.leadingZeros > currentBest) {
                            _bestCandidate.value = candidate
                        }
                    },
                    onStatsUpdate = { hps, total ->
                        if (isActive) {
                            _hashesPerSecond.value = hps
                            _totalHashes.value = total
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Mining failed"
            } finally {
                // mineWork has fully stopped here, so no more callbacks can arrive.
                // Only reset if no newer session has taken over.
                if (miningJob === self) {
                    _isMining.value = false
                    _hashesPerSecond.value = 0L
                }
            }
        }
    }

    fun stopMining() {
        miningJob?.cancel()
        _isMining.value = false
        _hashesPerSecond.value = 0L
    }

    fun submitBestWork() {
        val session = walletRepository.session.value as? WalletSession.Connected ?: return
        val candidate = _bestCandidate.value ?: run {
            _errorMessage.value = "Start mining first to find a valid Proof-of-Work nonce"
            return
        }

        stopMining()

        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            _statusMessage.value = null

            kaleFarmService.submitWork(
                farmerAddress = session.contractId,
                hash = candidate.hash,
                nonce = candidate.nonce
            )
                .onSuccess { hash ->
                    _statusMessage.value =
                        "Work submitted (${candidate.leadingZeros} zeros)! Tx: ${hash.take(8)}…"
                    refreshAll()
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Work submission failed"
                }

            _isSubmitting.value = false
        }
    }

    fun harvest(blockIndex: UInt) {
        val session = walletRepository.session.value as? WalletSession.Connected ?: return

        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            _statusMessage.value = null

            kaleFarmService.harvest(session.contractId, blockIndex)
                .onSuccess { hash ->
                    _statusMessage.value = "Harvested block #$blockIndex! Tx: ${hash.take(8)}…"
                    refreshAll()
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Harvest failed"
                }

            _isSubmitting.value = false
        }
    }

    private fun startEpochTicker() {
        timerJob = viewModelScope.launch {
            var zeroTickCount = 0
            while (isActive) {
                delay(1_000L)
                val state = _chainState.value ?: continue
                updateRemainingSeconds(state)

                if (_epochRemainingSeconds.value == 0L) {
                    if (zeroTickCount % 4 == 0) {
                        pollForNextBlock()
                    }
                    zeroTickCount++
                } else {
                    zeroTickCount = 0
                }
            }
        }
    }

    private fun updateRemainingSeconds(state: KaleFarmChainState) {
        val blockTimestamp = state.currentBlock?.timestamp?.toLong() ?: run {
            _epochRemainingSeconds.value = null
            return
        }
        val nowSeconds = Clock.System.now().epochSeconds
        val elapsed = (nowSeconds - blockTimestamp).coerceAtLeast(0L)
        val remaining = (KaleFarmService.EPOCH_DURATION_SECONDS - elapsed).coerceAtLeast(0L)
        _epochRemainingSeconds.value = remaining
    }

    override fun onCleared() {
        stopMining()
        timerJob?.cancel()
        super.onCleared()
    }
}