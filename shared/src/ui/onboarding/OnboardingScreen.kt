package xyz.myben.wallet.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.compose.viewmodel.koinViewModel
import xyz.myben.wallet.ui.components.BenDotSpinner
import xyz.myben.wallet.ui.components.BenAvatar

@Composable
fun OnboardingScreen(
    onAuthenticated: () -> Unit,
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var selectedLanguage by remember { mutableStateOf("English") }
    val supportedLanguages = remember { listOf("English", "Español") }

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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(0.8f))

            BenAvatar(modifier = Modifier.size(160.dp))

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Your\nAccount",
                style = MaterialTheme.typography.displayMedium,
                lineHeight = 44.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Select one option.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(40.dp))

            if (isLoading) {
                Column(
                    modifier = Modifier.height(96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BenDotSpinner(modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Settin' things up for you...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                SplitAuthButtons(
                    onCreateClick = {
                        viewModel.createPasskeyWallet(
                            userName = "Ben Wallet",
                            onSuccess = onAuthenticated
                        )
                    },
                    onSignInClick = {
                        viewModel.connectPasskeyWallet(
                            onSuccess = onAuthenticated
                        )
                    }
                )
            }

            errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            LanguageSelectorPill(
                selectedLanguage = selectedLanguage,
                languages = supportedLanguages,
                onLanguageSelected = { selectedLanguage = it },
                enabled = !isLoading
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SplitAuthButtons(
    onCreateClick: () -> Unit,
    onSignInClick: () -> Unit
) {
    // Asymmetric pill shapes: rounded outer corners (24.dp), subtle inner corners (6.dp)
    val leftPillShape = RoundedCornerShape(
        topStart = 24.dp,
        bottomStart = 24.dp,
        topEnd = 6.dp,
        bottomEnd = 6.dp
    )
    val rightPillShape = RoundedCornerShape(
        topStart = 6.dp,
        bottomStart = 6.dp,
        topEnd = 24.dp,
        bottomEnd = 24.dp
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Button(
            onClick = onCreateClick,
            shape = leftPillShape,
            contentPadding = PaddingValues(horizontal = 24.dp),
            modifier = Modifier
                .width(126.dp)
                .height(48.dp)
        ) {
            Text(
                text = "Create",
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Tall thin vertical divider between the two pills
        Box(
            modifier = Modifier
                .width(1.5.dp)
                .height(92.dp)
                .background(MaterialTheme.colorScheme.primary)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Button(
            onClick = onSignInClick,
            shape = rightPillShape,
            contentPadding = PaddingValues(horizontal = 24.dp),
            modifier = Modifier
                .width(126.dp)
                .height(48.dp)
        ) {
            Text(
                text = "Sign In",
            )
        }
    }
}

@Composable
private fun LanguageSelectorPill(
    selectedLanguage: String,
    languages: List<String>,
    onLanguageSelected: (String) -> Unit,
    enabled: Boolean
) {
    var expanded by remember { mutableStateOf(false) }

    val leftSegmentShape = RoundedCornerShape(
        topStart = 20.dp,
        bottomStart = 20.dp,
        topEnd = 4.dp,
        bottomEnd = 4.dp
    )
    val rightSegmentShape = RoundedCornerShape(
        topStart = 4.dp,
        bottomStart = 4.dp,
        topEnd = 20.dp,
        bottomEnd = 20.dp
    )

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(enabled = enabled) { expanded = true }
        ) {
            // Left segment: Globe icon + Language name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(38.dp)
                    .clip(leftSegmentShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(start = 14.dp, end = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = "Language",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = selectedLanguage,
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            // Right segment: Dropdown chevron
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(38.dp)
                    .width(42.dp)
                    .clip(rightSegmentShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select language",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            languages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language) },
                    onClick = {
                        onLanguageSelected(language)
                        expanded = false
                    }
                )
            }
        }
    }
}