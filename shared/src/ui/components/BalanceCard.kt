package xyz.myben.wallet.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xyz.myben.wallet.data.SupportedAsset
import xyz.myben.wallet.data.repository.WalletBalances

@Composable
fun BalancesCard(
    balances: WalletBalances,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SupportedAsset.all.forEach { asset ->
                BalanceRow(
                    asset = asset,
                    amount = balances[asset]
                )
            }
        }
    }
}

@Composable
private fun BalanceRow(
    asset: SupportedAsset,
    amount: String
) {
    val formattedAmount = listOfNotNull(amount, asset.symbol)
        .joinToString(" ")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = asset.code,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = formattedAmount,
            style = if (asset.isPrimary) {
                MaterialTheme.typography.titleLarge
            } else {
                MaterialTheme.typography.titleMedium
            },
            fontWeight = if (asset.isPrimary) FontWeight.Bold else null
        )
    }
}