package xyz.myben.wallet.hal

import android.content.Context
import android.os.Build

class AndroidAppInfoProvider(private val context: Context) : AppInfoProvider {
    override val version: AppVersionInfo by lazy {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode.toString()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toString()
        }
        AppVersionInfo(
            versionName = pkgInfo.versionName ?: "0.0.0",
            buildNumber = code
        )
    }
}