package xyz.myben.wallet.crypto

/**
 * Pure-Kotlin Keccak-256 implementation (0x01 domain separator) matching
 * Soroban `env.crypto().keccak256(...)` used by the KALE farming contract.
 */
object Keccak256 {
    private val ROUND_CONSTANTS = longArrayOf(
        0x0000000000000001L, 0x0000000000008082L, -0x7fffffffffff7f76L, -0x7fffffff7fff8000L,
        0x000000000000808BL, 0x0000000080000001L, -0x7fffffff7fff7f7FL, -0x7fffffffffff7ff7L,
        0x000000000000008AL, 0x0000000000000088L, 0x0000000080008009L, 0x000000008000000AL,
        0x000000008000808BL, -0x7fffffffffffff75L, -0x7fffffffffff7f77L, -0x7fffffffffff7ffDL,
        -0x7fffffffffff7ffEL, -0x7fffffffffffff80L, 0x000000000000800AL, -0x7fffffff7ffffff6L,
        -0x7fffffff7fff7f7FL, -0x7fffffffffff7f80L, 0x0000000080000001L, -0x7fffffff7fff7ff8L
    )

    private val ROTATION_OFFSETS = intArrayOf(
        0, 1, 62, 28, 27,
        36, 44, 6, 55, 20,
        3, 10, 43, 25, 39,
        41, 45, 15, 21, 8,
        18, 2, 61, 56, 14
    )

    fun hash(input: ByteArray): ByteArray {
        val state = LongArray(25)
        val rateBytes = 136 // 1088 bits for Keccak-256

        // Absorb full blocks
        var offset = 0
        while (offset + rateBytes <= input.size) {
            xorBlock(state, input, offset, rateBytes)
            keccakF1600(state)
            offset += rateBytes
        }

        // Final padded block
        val padded = ByteArray(rateBytes)
        val remaining = input.size - offset
        input.copyInto(padded, destinationOffset = 0, startIndex = offset, endIndex = input.size)
        padded[remaining] = 0x01
        padded[rateBytes - 1] = (padded[rateBytes - 1].toInt() or 0x80).toByte()

        xorBlock(state, padded, 0, rateBytes)
        keccakF1600(state)

        // Squeeze 32 bytes
        val out = ByteArray(32)
        for (i in 0 until 4) {
            val lane = state[i]
            val base = i * 8
            out[base] = (lane and 0xFF).toByte()
            out[base + 1] = ((lane ushr 8) and 0xFF).toByte()
            out[base + 2] = ((lane ushr 16) and 0xFF).toByte()
            out[base + 3] = ((lane ushr 24) and 0xFF).toByte()
            out[base + 4] = ((lane ushr 32) and 0xFF).toByte()
            out[base + 5] = ((lane ushr 40) and 0xFF).toByte()
            out[base + 6] = ((lane ushr 48) and 0xFF).toByte()
            out[base + 7] = ((lane ushr 56) and 0xFF).toByte()
        }
        return out
    }

    private fun xorBlock(state: LongArray, block: ByteArray, offset: Int, length: Int) {
        val words = length / 8
        for (i in 0 until words) {
            val b = offset + i * 8
            val lane = (block[b].toLong() and 0xFF) or
                    ((block[b + 1].toLong() and 0xFF) shl 8) or
                    ((block[b + 2].toLong() and 0xFF) shl 16) or
                    ((block[b + 3].toLong() and 0xFF) shl 24) or
                    ((block[b + 4].toLong() and 0xFF) shl 32) or
                    ((block[b + 5].toLong() and 0xFF) shl 40) or
                    ((block[b + 6].toLong() and 0xFF) shl 48) or
                    ((block[b + 7].toLong() and 0xFF) shl 56)
            state[i] = state[i] xor lane
        }
    }

    private fun keccakF1600(state: LongArray) {
        val c = LongArray(5)
        val d = LongArray(5)
        val b = LongArray(25)

        for (round in 0 until 24) {
            // Theta
            for (x in 0 until 5) {
                c[x] = state[x] xor state[x + 5] xor state[x + 10] xor state[x + 15] xor state[x + 20]
            }
            for (x in 0 until 5) {
                d[x] = c[(x + 4) % 5] xor c[(x + 1) % 5].rotateLeft(1)
            }
            for (x in 0 until 5) {
                val dx = d[x]
                for (y in 0 until 5) {
                    state[x + y * 5] = state[x + y * 5] xor dx
                }
            }

            // Rho & Pi
            for (x in 0 until 5) {
                for (y in 0 until 5) {
                    val idx = x + y * 5
                    val newX = y
                    val newY = (2 * x + 3 * y) % 5
                    b[newX + newY * 5] = state[idx].rotateLeft(ROTATION_OFFSETS[idx])
                }
            }

            // Chi
            for (y in 0 until 5) {
                val row = y * 5
                for (x in 0 until 5) {
                    state[row + x] = b[row + x] xor (b[row + (x + 1) % 5].inv() and b[row + (x + 2) % 5])
                }
            }

            // Iota
            state[0] = state[0] xor ROUND_CONSTANTS[round]
        }
    }
}