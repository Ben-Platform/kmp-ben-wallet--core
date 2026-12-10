package xyz.myben.wallet.hal

actual val availableProcessors: Int
    get() = Runtime.getRuntime().availableProcessors()