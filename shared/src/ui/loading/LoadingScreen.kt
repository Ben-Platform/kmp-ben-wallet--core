package xyz.myben.wallet.ui.loading

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import xyz.myben.wallet.ui.components.BenDotSpinner
import xyz.myben.wallet.ui.components.BenAvatar

@Composable
fun LoadingScreen(
    title: String = "Hold Your Horses!",
    subtitle: String = "Ben is on his way."
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            BenAvatar(modifier = Modifier.size(160.dp))

            Spacer(modifier = Modifier.height(36.dp))

            // title
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // subtitle
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(44.dp))

            // Custom 12-Dot Graduated Green Spinner
            BenDotSpinner(modifier = Modifier.size(112.dp))
        }
    }
}
