package xyz.myben.wallet.stellar

import com.soneso.stellar.sdk.Address
import com.soneso.stellar.sdk.StrKey
import com.soneso.stellar.sdk.rpc.SorobanServer
import com.soneso.stellar.sdk.scval.Scv
import com.soneso.stellar.sdk.smartaccount.oz.OZSmartAccountKit
import com.soneso.stellar.sdk.xdr.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.myben.wallet.core.config.Config
import xyz.myben.wallet.crypto.Keccak256
import kotlin.random.Random
import kotlin.time.TimeSource

data class KaleBlockInfo(
    val index: UInt,
    val timestamp: ULong,
    val entropy: ByteArray,
    val totalStakeStroops: Long,
    val normalizedTotal: Long
)

data class KalePailInfo(
    val blockIndex: UInt,
    val sequence: UInt,
    val gap: UInt?,
    val stakeStroops: Long,
    val zeros: UInt?
)

data class KaleFarmChainState(
    val currentBlockIndex: UInt,
    val currentBlock: KaleBlockInfo?,
    val currentPail: KalePailInfo?,
    val harvestableBlocks: List<UInt>
)

data class KaleWorkCandidate(
    val hash: ByteArray,
    val nonce: ULong,
    val leadingZeros: UInt
)

// Hashes per batch between cancellation checks / progress messages (~ms range per worker).
private const val BATCH = 4096

private sealed interface MinerEvent {
    class Progress(val hashes: Int) : MinerEvent
    class Hit(val nonce: Long, val digest: ByteArray, val zeros: UInt) : MinerEvent
}

class KaleFarmService(
    private val kit: OZSmartAccountKit
) {
    private val sorobanServer by lazy {
        SorobanServer(kit.config.rpcUrl)
    }

    companion object {
        const val KALE_FARM_CONTRACT_ID = Config.KALE_FARM_CONTRACT_ID
        const val EPOCH_DURATION_SECONDS = 300L // ~5 minutes per KALE block
        const val STROOPS_PER_KALE = 10_000_000L
    }

    /**
     * Fetches the current KALE FarmIndex, current Block data, the farmer's active Pail,
     * and checks the last few blocks for unharvested rewards.
     */
    suspend fun fetchFarmState(farmerAddress: String): Result<KaleFarmChainState> = runCatching {
        val currentIndex = readFarmIndex()
        val currentBlock = readBlock(currentIndex)
        val currentPail = readPail(farmerAddress, currentIndex)

        // Scan up to 12 prior blocks (~1 hour) for any unharvested pails with stake > 0 or zeros != null
        val harvestable = mutableListOf<UInt>()
        val lookbackStart = if (currentIndex > 12u) currentIndex - 12u else 1u
        if (currentIndex > 0u) {
            for (idx in (currentIndex - 1u) downTo lookbackStart) {
                val pastPail = readPail(farmerAddress, idx)
                if (pastPail != null && (pastPail.stakeStroops > 0L || pastPail.zeros != null)) {
                    harvestable.add(idx)
                }
            }
        }

        KaleFarmChainState(
            currentBlockIndex = currentIndex,
            currentBlock = currentBlock,
            currentPail = currentPail,
            harvestableBlocks = harvestable
        )
    }

    /**
     * Submits `plant(farmer: Address, amount: i128)`.
     * Requires WebAuthn passkey signature because KALE transfers `amount` from the farmer's wallet.
     */
    suspend fun plant(farmerAddress: String, amountStroops: Long): Result<String> = runCatching {
        val hostFunction = HostFunctionXdr.InvokeContract(
            InvokeContractArgsXdr(
                contractAddress = Address(KALE_FARM_CONTRACT_ID).toSCAddress(),
                functionName = SCSymbolXdr("plant"),
                args = listOf(
                    Address(farmerAddress).toSCVal(),
                    int128ScVal(amountStroops)
                )
            )
        )
        val result = kit.transactionOperations.submit(hostFunction, emptyList())
        if (!result.success) {
            throw IllegalStateException(result.error ?: "Plant transaction failed")
        }
        result.hash ?: ""
    }

    /**
     * Submits `work(farmer: Address, hash: BytesN<32>, nonce: u64)`.
     * Does NOT require farmer auth on-chain, so `submit` executes without a biometric prompt.
     */
    suspend fun submitWork(
        farmerAddress: String,
        hash: ByteArray,
        nonce: ULong
    ): Result<String> = runCatching {
        val hostFunction = HostFunctionXdr.InvokeContract(
            InvokeContractArgsXdr(
                contractAddress = Address(KALE_FARM_CONTRACT_ID).toSCAddress(),
                functionName = SCSymbolXdr("work"),
                args = listOf(
                    Address(farmerAddress).toSCVal(),
                    SCValXdr.Bytes(SCBytesXdr(hash)),
                    SCValXdr.U64(Uint64Xdr(nonce))
                )
            )
        )
        val result = kit.transactionOperations.submit(hostFunction, emptyList())

        if (!result.success) {
            throw IllegalStateException(result.error ?: "Work submission failed")
        }
        result.hash ?: ""
    }

    /**
     * Submits `harvest(farmer: Address, index: u32)`.
     */
    suspend fun harvest(farmerAddress: String, blockIndex: UInt): Result<String> = runCatching {
        val hostFunction = HostFunctionXdr.InvokeContract(
            InvokeContractArgsXdr(
                contractAddress = Address(KALE_FARM_CONTRACT_ID).toSCAddress(),
                functionName = SCSymbolXdr("harvest"),
                args = listOf(
                    Address(farmerAddress).toSCVal(),
                    SCValXdr.U32(Uint32Xdr(blockIndex))
                )
            )
        )
        val result = kit.transactionOperations.submit(hostFunction, emptyList())
        if (!result.success) {
            throw IllegalStateException(result.error ?: "Harvest transaction failed")
        }
        result.hash ?: ""
    }

    /**
     * Runs Proof-of-Work Keccak-256 hashing on Dispatchers.Default until cancelled,
     * reporting each new best candidate and periodic hash rate updates.
     */
    suspend fun mineWork(
        blockIndex: UInt,
        entropy: ByteArray,
        farmerContractAddress: String,
        onNewBest: (KaleWorkCandidate) -> Unit,
        onStatsUpdate: (hashesPerSecond: Long, totalHashes: Long) -> Unit,
        // Best zeros already found for this block (e.g. before a pause). Only strictly better hits are reported.
        initialBestZeros: UInt = 0u,
        // expect/actual, leave at least 1 for collector/UI
        threads: Int = 2// defaultMinerThreads()
    ) = withContext(Dispatchers.Default) {
        val farmerBytes = StrKey.decodeContract(farmerContractAddress)
        require(entropy.size == 32) { "Entropy must be 32 bytes" }
        require(farmerBytes.size == 32) { "Farmer contract ID must decode to 32 bytes" }

        // Preimage layout (76 bytes):
        // [0..4]   blockIndex (u32 BE)
        // [4..12]  nonce (u64 BE)
        // [12..44] entropy (32B)
        // [44..76] farmer (32B)
        val scanner = KaleScanner(blockIndex, entropy, farmerBytes) // immutable, shared by all workers
        val events = Channel<MinerEvent>(Channel.UNLIMITED)
        val mark = TimeSource.Monotonic.markNow()

        // Workers: no shared mutable state at all. They only push small messages into the channel.
        repeat(threads) {
            launch {
                var nonce = Random.nextLong() // each worker starts at its own random 64-bit nonce
                var best = initialBestZeros.toInt() // this worker's own best; the collector keeps the global one
                while (isActive) {
                    var remaining = BATCH
                    while (remaining > 0) {
                        val mask = KaleScanner.maskForZeros(best + 1)
                        val hit = scanner.scan(nonce, remaining, mask)
                        if (hit < 0) {
                            nonce += remaining
                            remaining = 0
                        } else {
                            val hitNonce = nonce + hit
                            nonce = hitNonce + 1
                            remaining -= hit + 1

                            // Rare path: build the real digest and count zeros authoritatively.
                            val digest = scanner.digest(hitNonce)
                            val zeros = countLeadingHexZeros(digest)
                            if (zeros.toInt() > best) {
                                best = zeros.toInt()
                                events.trySend(MinerEvent.Hit(hitNonce, digest, zeros))
                            }
                        }
                    }
                    events.trySend(MinerEvent.Progress(BATCH))
                }
            }
        }

        // Collector: the only place that touches totals/best and the only caller of the callbacks,
        // so callbacks are sequential (never concurrent) and best is strictly improving.
        launch {
            var totalHashes = 0L
            var bestZeros = initialBestZeros
            var lastReportSeconds = 0.0
            for (event in events) {
                when (event) {
                    is MinerEvent.Hit -> if (event.zeros > bestZeros) {
                        bestZeros = event.zeros
                        onNewBest(
                            KaleWorkCandidate(
                                hash = event.digest,
                                nonce = event.nonce.toULong(),
                                leadingZeros = event.zeros
                            )
                        )
                    }
                    is MinerEvent.Progress -> {
                        totalHashes += event.hashes
                        val elapsedSec = mark.elapsedNow().inWholeMilliseconds / 1000.0
                        if (elapsedSec - lastReportSeconds >= 0.4) {
                            val hps = if (elapsedSec > 0) (totalHashes / elapsedSec).toLong() else 0L
                            onStatsUpdate(hps, totalHashes)
                            lastReportSeconds = elapsedSec
                        }
                    }
                }
            }
        }
    }

    private fun countLeadingHexZeros(bytes: ByteArray): UInt {
        var count = 0u
        for (byte in bytes) {
            val unsigned = byte.toInt() and 0xFF
            if (unsigned == 0) {
                count += 2u
            } else {
                if ((unsigned ushr 4) == 0) {
                    count += 1u
                }
                break
            }
        }
        return count
    }

//    private suspend fun readFarmIndex(): UInt {
//        val key = SCValXdr.Vec(
//            SCVecXdr(listOf(SCValXdr.Sym(SCSymbolXdr("FarmIndex"))))
//        )
//        val entryVal = getContractDataVal(key, SorobanServer.Durability.PERSISTENT)
//            ?: return 0u
//
//        return (entryVal as? SCValXdr.U32)?.value?.value ?: 0u
//    }

    private suspend fun readFarmIndex(): UInt {
        val response = sorobanServer.getContractData(
            contractId = KALE_FARM_CONTRACT_ID,
            key = Scv.toLedgerKeyContractInstance(),
            durability = SorobanServer.Durability.PERSISTENT
        ) ?: throw IllegalStateException("KALE contract instance not found on ${kit.config.rpcUrl}")

        val entryXdr = response.xdr
            ?: throw IllegalStateException("Empty XDR from getContractData")

        val decoded = LedgerEntryDataXdr.fromXdrBase64(entryXdr)


        val contractDataVal = (decoded as? LedgerEntryDataXdr.ContractData)?.value?.`val`

        val instanceStorage = ((decoded as? LedgerEntryDataXdr.ContractData)
            ?.value?.`val` as? SCValXdr.Instance)
            ?.value?.storage?.value
            ?: throw IllegalStateException("Unexpected contract instance XDR: $decoded")

        val farmIndexEntry = instanceStorage.firstOrNull { entry ->
            when (val k = entry.key) {
                is SCValXdr.Vec -> (k.value?.value?.firstOrNull() as? SCValXdr.Sym)?.value?.value == "FarmIndex"
                is SCValXdr.Sym -> k.value.value == "FarmIndex"
                else -> false
            }
        } ?: throw IllegalStateException("FarmIndex key not found in keys: ${instanceStorage.map { it.key }}")

        return (farmIndexEntry.`val` as? SCValXdr.U32)?.value?.value
            ?: throw IllegalStateException("FarmIndex value is not U32: ${farmIndexEntry.`val`}")
    }

    private suspend fun readBlock(index: UInt): KaleBlockInfo? {
        if (index == 0u) return null
        val key = SCValXdr.Vec(
            SCVecXdr(
                listOf(
                    SCValXdr.Sym(SCSymbolXdr("Block")),
                    SCValXdr.U32(Uint32Xdr(index))
                )
            )
        )
        val mapEntries = (getContractDataVal(key, SorobanServer.Durability.TEMPORARY) as? SCValXdr.Map)
            ?.value?.value ?: return null

        val fields = mapEntries.associate { entry ->
            val name = (entry.key as? SCValXdr.Sym)?.value?.value.orEmpty()
            name to entry.`val`
        }

        val timestamp = (fields["timestamp"] as? SCValXdr.U64)?.value?.value ?: 0uL
        val entropy = (fields["entropy"] as? SCValXdr.Bytes)?.value?.value ?: ByteArray(32)
        val stakedTotal = parseInt128(fields["staked_total"])
        val normalizedTotal = parseInt128(fields["normalized_total"])

        return KaleBlockInfo(
            index = index,
            timestamp = timestamp,
            entropy = entropy,
            totalStakeStroops = stakedTotal,
            normalizedTotal = normalizedTotal
        )
    }

    private suspend fun readPail(farmerAddress: String, index: UInt): KalePailInfo? {
        if (index == 0u) return null
        val key = SCValXdr.Vec(
            SCVecXdr(
                listOf(
                    SCValXdr.Sym(SCSymbolXdr("Pail")),
                    Address(farmerAddress).toSCVal(),
                    SCValXdr.U32(Uint32Xdr(index))
                )
            )
        )
        val mapEntries = (getContractDataVal(key, SorobanServer.Durability.TEMPORARY) as? SCValXdr.Map)
            ?.value?.value ?: return null

        val fields = mapEntries.associate { entry ->
            val name = (entry.key as? SCValXdr.Sym)?.value?.value.orEmpty()
            name to entry.`val`
        }

        val sequence = (fields["sequence"] as? SCValXdr.U32)?.value?.value ?: 0u
        val gap = (fields["gap"] as? SCValXdr.U32)?.value?.value
        val stake = parseInt128(fields["stake"])
        val zeros = (fields["zeros"] as? SCValXdr.U32)?.value?.value

        return KalePailInfo(
            blockIndex = index,
            sequence = sequence,
            gap = gap,
            stakeStroops = stake,
            zeros = zeros
        )
    }

    private suspend fun getContractDataVal(
        key: SCValXdr,
        durability: SorobanServer.Durability
    ): SCValXdr? {
        val response = sorobanServer.getContractData(
            contractId = KALE_FARM_CONTRACT_ID,
            key = key,
            durability = durability
        )

        val entryXdr = response?.xdr ?: return null
        val decoded = LedgerEntryDataXdr.fromXdrBase64(entryXdr)
        return (decoded as? LedgerEntryDataXdr.ContractData)?.value?.`val`
    }

    private fun int128ScVal(value: Long): SCValXdr {
        val hi = if (value < 0L) -1L else 0L
        return SCValXdr.I128(
            Int128PartsXdr(
                hi = com.soneso.stellar.sdk.xdr.Int64Xdr(hi),
                lo = Uint64Xdr(value.toULong())
            )
        )
    }

    private fun parseInt128(scVal: SCValXdr?): Long {
        val parts = (scVal as? SCValXdr.I128)?.value ?: return 0L
        return parts.lo.value.toLong()
    }
}