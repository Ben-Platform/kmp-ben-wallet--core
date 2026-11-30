package xyz.myben.wallet

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import xyz.myben.wallet.core.auth.AndroidActivityProvider
import org.koin.android.ext.android.inject

class MainActivity : AppCompatActivity() {

    private val activityProvider: AndroidActivityProvider by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        activityProvider.setActivity(this)

        setContent {
            App()
        }
    }

    override fun onResume() {
        super.onResume()
        activityProvider.setActivity(this)
    }

    override fun onDestroy() {
        if (isFinishing) {
            activityProvider.setActivity(null)
        }
        super.onDestroy()
    }
}
