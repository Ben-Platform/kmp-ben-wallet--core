package xyz.myben.wallet.ui.settings

import androidx.lifecycle.ViewModel
import xyz.myben.wallet.core.config.Config
import xyz.myben.wallet.hal.AppInfoProvider
import xyz.myben.wallet.hal.AppVersionInfo

class AboutViewModel(
    appInfoProvider: AppInfoProvider
) : ViewModel() {
    val versionInfo: AppVersionInfo = appInfoProvider.version
    val gitbookUrl: String = Config.GITBOOK_URL
    val githubUrl: String = Config.GITHUB_URL
}