package xyz.myben.wallet.hal

data class AppVersionInfo(
    val versionName: String,
    val buildNumber: String
) {
    val formatted: String
        get() = "v$versionName ($buildNumber)"
}

interface AppInfoProvider {
    val version: AppVersionInfo
}