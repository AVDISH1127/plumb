package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.PlumbCard
import com.example.ui.components.PlumbLogoMark
import com.example.ui.theme.IbmPlexSerifFontFamily
import com.example.ui.theme.PlumbAppBackground
import com.example.ui.theme.PlumbTheme

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val c = PlumbTheme.colors

    var isAutoChecking by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAutoChecking = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isAutoChecking = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        PlumbAppBackground(modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlumbLogoMark(modifier = Modifier.size(38.dp))
                Text(
                    text = "Plumb",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = IbmPlexSerifFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp
                    ),
                    color = c.ink
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Private budget tracker that keeps your month on pace.",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = IbmPlexSerifFontFamily,
                    fontSize = 30.sp,
                    lineHeight = 36.sp
                ),
                color = c.ink
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Log spending, income, and transfers, set monthly category limits, track savings goals, and see whether you are on pace.",
                style = MaterialTheme.typography.bodyLarge,
                color = c.inkSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            PlumbCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PlumbFeatureItem(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = "Monthly pace & health score",
                        subtitle = "Know your safe daily allowance, even-pace marker, and daily spending heatmap."
                    )
                    PlumbFeatureItem(
                        icon = Icons.Outlined.PieChart,
                        title = "50 / 30 / 20 & category limits",
                        subtitle = "Set monthly caps per category and watch Needs, Wants, and Savings balance in real time."
                    )
                    PlumbFeatureItem(
                        icon = Icons.Outlined.Savings,
                        title = "Savings goals & synced ledger",
                        subtitle = "Track target dates alongside your private per-account cloud backup."
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (errorMessage != null) {
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.bad,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }

            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading && !isAutoChecking,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.brand,
                    contentColor = c.brandInk,
                    disabledContainerColor = c.brand.copy(alpha = 0.5f),
                    disabledContentColor = c.brandInk
                ),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading || isAutoChecking) {
                    val authLabel = if (isAutoChecking) "Checking session…" else "Signing in…"
                    com.example.ui.components.PlumbFinanceLoader(
                        variant = com.example.ui.components.PlumbLoaderVariant.WALLET,
                        size = com.example.ui.components.PlumbLoaderSize.Inline,
                        tint = c.brandInk,
                        secondaryTint = c.brandInk.copy(alpha = 0.55f),
                        contentDescription = authLabel
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = authLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.sign_in_with_google),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    errorMessage = null
                    onContinueAsGuest()
                },
                enabled = !isLoading && !isAutoChecking,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.3.dp, if (c.isGlassSurface) c.glassBorder else c.lineStrong.copy(alpha = 0.75f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (c.isGlassSurface) c.glassSurface else c.surface,
                    contentColor = c.ink,
                    disabledContentColor = c.inkSecondary.copy(alpha = 0.6f)
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guest_sign_in_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.continue_as_guest),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Sign in with Google for cloud backup, or continue as Guest to store data locally on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary,
                textAlign = TextAlign.Start
            )
        }
        }
    }
}

@Composable
private fun PlumbFeatureItem(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val c = PlumbTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.noteBg)
                .border(BorderStroke(1.dp, c.noteLine), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.brand,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
            )
        }
    }
}
