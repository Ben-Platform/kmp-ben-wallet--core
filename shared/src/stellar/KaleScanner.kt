package xyz.myben.wallet.stellar

import xyz.myben.wallet.crypto.Keccak256

/**
 * Specialised Keccak-256 "scanner" for the KALE preimage (76 bytes, always a single 136-byte block):
 *
 *   [0..4] blockIndex u32 BE | [4..12] nonce u64 BE | [12..44] entropy | [44..76] farmer
 *
 * Only the nonce changes between attempts, so:
 *  - lanes 2..16 of the absorbed block (entropy, farmer, padding) are precomputed once,
 *  - only lanes 0 and 1 are patched per nonce,
 *  - the final round computes lane 0 only (all we need for the leading-zero test),
 *  - the difficulty test is one AND + compare on lane 0, no digest array is ever built.
 *
 * Immutable after construction, so one instance can be shared by any number of threads.
 */
class KaleScanner(blockIndex: UInt, entropy: ByteArray, farmer: ByteArray) {
    private val t0: Long
    private val t1: Long
    private val t2: Long; private val t3: Long; private val t4: Long; private val t5: Long
    private val t6: Long; private val t7: Long; private val t8: Long; private val t9: Long
    private val t10: Long; private val t11: Long; private val t12: Long; private val t13: Long
    private val t14: Long; private val t15: Long; private val t16: Long

    private val preimageTemplate = ByteArray(76)

    init {
        require(entropy.size == 32) { "Entropy must be 32 bytes" }
        require(farmer.size == 32) { "Farmer must be 32 bytes" }

        val idx = blockIndex.toInt()
        preimageTemplate[0] = (idx ushr 24).toByte()
        preimageTemplate[1] = (idx ushr 16).toByte()
        preimageTemplate[2] = (idx ushr 8).toByte()
        preimageTemplate[3] = idx.toByte()
        entropy.copyInto(preimageTemplate, destinationOffset = 12)
        farmer.copyInto(preimageTemplate, destinationOffset = 44)

        // The padded 136-byte block with the nonce bytes left at zero.
        val block = ByteArray(136)
        preimageTemplate.copyInto(block)
        block[76] = 0x01
        block[135] = (block[135].toInt() or 0x80).toByte()

        t0 = readLongLE(block, 0);   t1 = readLongLE(block, 8)
        t2 = readLongLE(block, 16);  t3 = readLongLE(block, 24)
        t4 = readLongLE(block, 32);  t5 = readLongLE(block, 40)
        t6 = readLongLE(block, 48);  t7 = readLongLE(block, 56)
        t8 = readLongLE(block, 64);  t9 = readLongLE(block, 72)
        t10 = readLongLE(block, 80); t11 = readLongLE(block, 88)
        t12 = readLongLE(block, 96); t13 = readLongLE(block, 104)
        t14 = readLongLE(block, 112); t15 = readLongLE(block, 120)
        t16 = readLongLE(block, 128)
    }

    /**
     * Tries nonces [startNonce, startNonce + count). Returns the offset (0 until count) of the first
     * nonce whose digest has (lane0 AND mask) == 0, or -1 if none. Allocation-free.
     * Get the mask from [maskForZeros].
     */
    fun scan(startNonce: Long, count: Int, mask: Long): Int {
        var n = startNonce
        for (i in 0 until count) {
            val l0 = t0 or ((bswap32((n ushr 32).toInt()).toLong() and 0xFFFFFFFFL) shl 32)
            val l1 = t1 or (bswap32(n.toInt()).toLong() and 0xFFFFFFFFL)
            if ((lane0AfterPermutation(l0, l1) and mask) == 0L) return i
            n++
        }
        return -1
    }

    /** Full 32-byte digest for one nonce (use for reporting hits; not for the hot loop). */
    fun digest(nonce: Long): ByteArray {
        val pre = preimageTemplate.copyOf()
        for (i in 0 until 8) pre[4 + i] = (nonce ushr (56 - 8 * i)).toByte()
        return Keccak256.hash(pre)
    }

    private fun lane0AfterPermutation(l0: Long, l1: Long): Long {
        val rc = RC
        var a0 = l0
        var a1 = l1
        var a2 = t2
        var a3 = t3
        var a4 = t4
        var a5 = t5
        var a6 = t6
        var a7 = t7
        var a8 = t8
        var a9 = t9
        var a10 = t10
        var a11 = t11
        var a12 = t12
        var a13 = t13
        var a14 = t14
        var a15 = t15
        var a16 = t16
        var a17 = 0L
        var a18 = 0L
        var a19 = 0L
        var a20 = 0L
        var a21 = 0L
        var a22 = 0L
        var a23 = 0L
        var a24 = 0L

        for (round in 0 until 23) {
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
            a0 = b0 xor (b1.inv() and b2) xor rc[round]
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

        // Last round: only lane 0 of the output is needed.
        val c0 = a0 xor a5 xor a10 xor a15 xor a20
        val c1 = a1 xor a6 xor a11 xor a16 xor a21
        val c2 = a2 xor a7 xor a12 xor a17 xor a22
        val c3 = a3 xor a8 xor a13 xor a18 xor a23
        val c4 = a4 xor a9 xor a14 xor a19 xor a24
        val d0 = c4 xor c1.rotateLeft(1)
        val d1 = c0 xor c2.rotateLeft(1)
        val d2 = c1 xor c3.rotateLeft(1)
        val b0 = a0 xor d0
        val b1 = (a6 xor d1).rotateLeft(44)
        val b2 = (a12 xor d2).rotateLeft(43)
        return b0 xor (b1.inv() and b2) xor rc[23]
    }

    companion object {
        /**
         * Mask such that (lane0 AND mask) == 0 means the digest starts with at least [zeros] hex zeros.
         * Digest byte 0 is the lowest byte of lane 0; its high nibble is the first hex digit.
         * For zeros >= 16 the mask is all ones (lane 0 == 0); callers must verify hits with the digest.
         */
        fun maskForZeros(zeros: Int): Long {
            if (zeros <= 0) return 0L
            if (zeros >= 16) return -1L
            val fullBytes = zeros / 2
            var mask = (1L shl (8 * fullBytes)) - 1L
            if (zeros % 2 == 1) mask = mask or (0xF0L shl (8 * fullBytes))
            return mask
        }

        private fun bswap32(x: Int): Int =
            (x shl 24) or ((x and 0xFF00) shl 8) or ((x ushr 8) and 0xFF00) or (x ushr 24)

        private fun readLongLE(b: ByteArray, o: Int): Long =
            (b[o].toLong() and 0xFF) or
                    ((b[o + 1].toLong() and 0xFF) shl 8) or
                    ((b[o + 2].toLong() and 0xFF) shl 16) or
                    ((b[o + 3].toLong() and 0xFF) shl 24) or
                    ((b[o + 4].toLong() and 0xFF) shl 32) or
                    ((b[o + 5].toLong() and 0xFF) shl 40) or
                    ((b[o + 6].toLong() and 0xFF) shl 48) or
                    ((b[o + 7].toLong() and 0xFF) shl 56)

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
    }
}