package xyz.myben.wallet.crypto

/**
 * Pure-Kotlin Keccak-256 (original Keccak padding 0x01, NOT NIST SHA3-256's 0x06),
 * matching Soroban `env.crypto().keccak256(...)`. Stateless and thread-safe.
 * Common-stdlib only (no JVM/Android APIs), so it also works in KMP commonMain.
 */
object Keccak256 {
    private const val RATE = 136 // bytes: (1600 - 2 * 256) / 8

    private val RC = longArrayOf(
        0x0000000000000001UL.toLong(),
        0x0000000000008082UL.toLong(),
        0x800000000000808AUL.toLong(),
        0x8000000080008000UL.toLong(),
        0x000000000000808BUL.toLong(),
        0x0000000080000001UL.toLong(),
        0x8000000080008081UL.toLong(),
        0x8000000000008009UL.toLong(),
        0x000000000000008AUL.toLong(),
        0x0000000000000088UL.toLong(),
        0x0000000080008009UL.toLong(),
        0x000000008000000AUL.toLong(),
        0x000000008000808BUL.toLong(),
        0x800000000000008BUL.toLong(),
        0x8000000000008089UL.toLong(),
        0x8000000000008003UL.toLong(),
        0x8000000000008002UL.toLong(),
        0x8000000000000080UL.toLong(),
        0x000000000000800AUL.toLong(),
        0x800000008000000AUL.toLong(),
        0x8000000080008081UL.toLong(),
        0x8000000000008080UL.toLong(),
        0x0000000080000001UL.toLong(),
        0x8000000080008008UL.toLong()
    )

    fun hash(input: ByteArray): ByteArray {
        val state = LongArray(25)

        // Absorb full blocks
        var offset = 0
        while (input.size - offset >= RATE) {
            for (i in 0 until RATE / 8) {
                state[i] = state[i] xor readLongLE(input, offset + i * 8)
            }
            keccakF1600(state)
            offset += RATE
        }

        // Final block: XOR the tail + padding straight into the state (no temp array).
        val remaining = input.size - offset
        for (i in 0 until remaining) {
            val lane = i ushr 3
            state[lane] = state[lane] xor ((input[offset + i].toLong() and 0xFF) shl ((i and 7) shl 3))
        }
        val padLane = remaining ushr 3
        state[padLane] = state[padLane] xor (0x01L shl ((remaining and 7) shl 3))
        state[16] = state[16] xor Long.MIN_VALUE // 0x80 in last rate byte (byte 135 = lane 16, top byte)
        keccakF1600(state)

        // Squeeze 32 bytes (little-endian)
        val out = ByteArray(32)
        for (i in 0 until 4) {
            var lane = state[i]
            val base = i * 8
            for (j in 0 until 8) {
                out[base + j] = lane.toByte()
                lane = lane ushr 8
            }
        }
        return out
    }

    private fun readLongLE(b: ByteArray, o: Int): Long =
        (b[o].toLong() and 0xFF) or
                ((b[o + 1].toLong() and 0xFF) shl 8) or
                ((b[o + 2].toLong() and 0xFF) shl 16) or
                ((b[o + 3].toLong() and 0xFF) shl 24) or
                ((b[o + 4].toLong() and 0xFF) shl 32) or
                ((b[o + 5].toLong() and 0xFF) shl 40) or
                ((b[o + 6].toLong() and 0xFF) shl 48) or
                ((b[o + 7].toLong() and 0xFF) shl 56)

    /** Keccak-f[1600] with all 25 lanes in local variables: no arrays, no bounds checks, no `% 5`. */
    private fun keccakF1600(s: LongArray) {
        var a0 = s[0]
        var a1 = s[1]
        var a2 = s[2]
        var a3 = s[3]
        var a4 = s[4]
        var a5 = s[5]
        var a6 = s[6]
        var a7 = s[7]
        var a8 = s[8]
        var a9 = s[9]
        var a10 = s[10]
        var a11 = s[11]
        var a12 = s[12]
        var a13 = s[13]
        var a14 = s[14]
        var a15 = s[15]
        var a16 = s[16]
        var a17 = s[17]
        var a18 = s[18]
        var a19 = s[19]
        var a20 = s[20]
        var a21 = s[21]
        var a22 = s[22]
        var a23 = s[23]
        var a24 = s[24]

        for (round in 0 until 24) {
            // Theta: column parities
            val c0 = a0 xor a5 xor a10 xor a15 xor a20
            val c1 = a1 xor a6 xor a11 xor a16 xor a21
            val c2 = a2 xor a7 xor a12 xor a17 xor a22
            val c3 = a3 xor a8 xor a13 xor a18 xor a23
            val c4 = a4 xor a9 xor a14 xor a19 xor a24
            val d0 = c4 xor c1.rotateLeft(1)
            val d1 = c0 xor c2.rotateLeft(1)
            val d2 = c1 xor c3.rotateLeft(1)
            val d3 = c2 xor c4.rotateLeft(1)
            val d4 = c3 xor c0.rotateLeft(1)

            // Theta (applied) + Rho + Pi, fused
            val b0 = a0 xor d0
            val b10 = (a1 xor d1).rotateLeft(1)
            val b20 = (a2 xor d2).rotateLeft(62)
            val b5 = (a3 xor d3).rotateLeft(28)
            val b15 = (a4 xor d4).rotateLeft(27)
            val b16 = (a5 xor d0).rotateLeft(36)
            val b1 = (a6 xor d1).rotateLeft(44)
            val b11 = (a7 xor d2).rotateLeft(6)
            val b21 = (a8 xor d3).rotateLeft(55)
            val b6 = (a9 xor d4).rotateLeft(20)
            val b7 = (a10 xor d0).rotateLeft(3)
            val b17 = (a11 xor d1).rotateLeft(10)
            val b2 = (a12 xor d2).rotateLeft(43)
            val b12 = (a13 xor d3).rotateLeft(25)
            val b22 = (a14 xor d4).rotateLeft(39)
            val b23 = (a15 xor d0).rotateLeft(41)
            val b8 = (a16 xor d1).rotateLeft(45)
            val b18 = (a17 xor d2).rotateLeft(15)
            val b3 = (a18 xor d3).rotateLeft(21)
            val b13 = (a19 xor d4).rotateLeft(8)
            val b14 = (a20 xor d0).rotateLeft(18)
            val b24 = (a21 xor d1).rotateLeft(2)
            val b9 = (a22 xor d2).rotateLeft(61)
            val b19 = (a23 xor d3).rotateLeft(56)
            val b4 = (a24 xor d4).rotateLeft(14)

            // Chi (+ Iota on lane 0)
            a0 = b0 xor (b1.inv() and b2) xor RC[round]
            a1 = b1 xor (b2.inv() and b3)
            a2 = b2 xor (b3.inv() and b4)
            a3 = b3 xor (b4.inv() and b0)
            a4 = b4 xor (b0.inv() and b1)
            a5 = b5 xor (b6.inv() and b7)
            a6 = b6 xor (b7.inv() and b8)
            a7 = b7 xor (b8.inv() and b9)
            a8 = b8 xor (b9.inv() and b5)
            a9 = b9 xor (b5.inv() and b6)
            a10 = b10 xor (b11.inv() and b12)
            a11 = b11 xor (b12.inv() and b13)
            a12 = b12 xor (b13.inv() and b14)
            a13 = b13 xor (b14.inv() and b10)
            a14 = b14 xor (b10.inv() and b11)
            a15 = b15 xor (b16.inv() and b17)
            a16 = b16 xor (b17.inv() and b18)
            a17 = b17 xor (b18.inv() and b19)
            a18 = b18 xor (b19.inv() and b15)
            a19 = b19 xor (b15.inv() and b16)
            a20 = b20 xor (b21.inv() and b22)
            a21 = b21 xor (b22.inv() and b23)
            a22 = b22 xor (b23.inv() and b24)
            a23 = b23 xor (b24.inv() and b20)
            a24 = b24 xor (b20.inv() and b21)
        }

        s[0] = a0
        s[1] = a1
        s[2] = a2
        s[3] = a3
        s[4] = a4
        s[5] = a5
        s[6] = a6
        s[7] = a7
        s[8] = a8
        s[9] = a9
        s[10] = a10
        s[11] = a11
        s[12] = a12
        s[13] = a13
        s[14] = a14
        s[15] = a15
        s[16] = a16
        s[17] = a17
        s[18] = a18
        s[19] = a19
        s[20] = a20
        s[21] = a21
        s[22] = a22
        s[23] = a23
        s[24] = a24
    }
}