package xyz.myben.wallet.stellar

import com.soneso.stellar.sdk.Address
import com.soneso.stellar.sdk.StrKey
import com.soneso.stellar.sdk.rpc.SorobanServer
import com.soneso.stellar.sdk.scval.Scv
import com.soneso.stellar.sdk.smartaccount.oz.OZSmartAccountKit
import com.soneso.stellar.sdk.xdr.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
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
        onStatsUpdate: (hashesPerSecond: Long, totalHashes: Long) -> Unit
    ) = withContext(Dispatchers.Default) {
        val farmerBytes = StrKey.decodeContract(farmerContractAddress)
        require(entropy.size == 32) { "Entropy must be 32 bytes" }
        require(farmerBytes.size == 32) { "Farmer contract ID must decode to 32 bytes" }

        // Preimage layout (76 bytes):
        // [0..4]   blockIndex (u32 BE)
        // [4..12]  nonce (u64 BE)
        // [12..44] entropy (32B)
        // [44..76] farmer (32B)
        val preimage = ByteArray(76)
        val idx = blockIndex.toInt()
        preimage[0] = (idx ushr 24).toByte()
        preimage[1] = (idx ushr 16).toByte()
        preimage[2] = (idx ushr 8).toByte()
        preimage[3] = idx.toByte()
        entropy.copyInto(preimage, destinationOffset = 12)
        farmerBytes.copyInto(preimage, destinationOffset = 44)

        var nonce = Random.nextLong().toULong()
        var bestZeros = 0u
        var totalHashes = 0L
        var batchHashes = 0L
        val mark = TimeSource.Monotonic.markNow()
        var lastReportSeconds = 0.0

        while (currentCoroutineContext().isActive) {
            val n = nonce.toLong()
            preimage[4] = (n ushr 56).toByte()
            preimage[5] = (n ushr 48).toByte()
            preimage[6] = (n ushr 40).toByte()
            preimage[7] = (n ushr 32).toByte()
            preimage[8] = (n ushr 24).toByte()
            preimage[9] = (n ushr 16).toByte()
            preimage[10] = (n ushr 8).toByte()
            preimage[11] = n.toByte()

            val digest = Keccak256.hash(preimage)
            val zeros = countLeadingHexZeros(digest)

            if (zeros > bestZeros) {
                bestZeros = zeros
                onNewBest(
                    KaleWorkCandidate(
                        hash = digest,
                        nonce = nonce,
                        leadingZeros = zeros
                    )
                )
            }

            nonce += 1uL
            totalHashes++
            batchHashes++

            if (batchHashes >= 4_000L) {
                val elapsedSec = mark.elapsedNow().inWholeMilliseconds / 1000.0
                if (elapsedSec - lastReportSeconds >= 0.4) {
                    val hps = if (elapsedSec > 0) (totalHashes / elapsedSec).toLong() else 0L
                    onStatsUpdate(hps, totalHashes)
                    lastReportSeconds = elapsedSec
                }
                batchHashes = 0L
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

        // MW
        println("KALE_DEBUG: response.xdr = ${response.xdr}")

        val entryXdr = response.xdr
            ?: throw IllegalStateException("Empty XDR from getContractData")

        val decoded = LedgerEntryDataXdr.fromXdrBase64(entryXdr)

        // MW
        println("KALE_DEBUG: decoded = $decoded")
        val contractDataVal = (decoded as? LedgerEntryDataXdr.ContractData)?.value?.`val`
        println("KALE_DEBUG: val class = ${contractDataVal?.let { it::class.simpleName }}, val = $contractDataVal")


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