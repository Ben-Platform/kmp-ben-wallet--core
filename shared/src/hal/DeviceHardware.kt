package xyz.myben.wallet.hal

expect val availableProcessors: Int

val recommendedMinerThreads: Int
    // MW use 1/3 of procs
    get() = (availableProcessors / 3).coerceAtLeast(1)