package com.example.game.level

/**
 * Pure Kotlin SplitMix64 deterministic PRNG.
 * Produces identical sequences across Android devices and JVM unit tests for any given seed.
 */
class DeterministicRandom(initialSeed: Long) {
    private var state: Long = initialSeed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216f // 2^24
    }

    fun nextFloat(min: Float, max: Float): Float {
        return min + nextFloat() * (max - min)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }

    fun nextInt(minInclusive: Int, maxInclusive: Int): Int {
        require(maxInclusive >= minInclusive)
        return minInclusive + nextInt(maxInclusive - minInclusive + 1)
    }

    fun nextBoolean(probabilityTrue: Float = 0.5f): Boolean = nextFloat() < probabilityTrue

    companion object {
        fun hashSeed(vararg inputs: Long): Long {
            var h = 0x517CC1B727220A95L
            for (v in inputs) {
                h = h xor (v + (-0x61c8864680b583ebL) + (h shl 6) + (h ushr 2))
            }
            return h
        }
    }
}
