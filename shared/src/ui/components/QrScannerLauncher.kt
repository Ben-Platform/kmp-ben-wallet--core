package xyz.myben.wallet.ui.components

import androidx.compose.runtime.Composable

@Composable
expect fun rememberQrScannerLauncher(
    onResult: (String) -> Unit,
    onError: (String) -> Unit = {}
): () -> Unit