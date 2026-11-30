package xyz.myben.wallet
import android.app.Application
import xyz.myben.wallet.core.di.initKoin
import org.koin.android.ext.koin.androidContext

class StellarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@StellarApplication)
        }
    }
}
