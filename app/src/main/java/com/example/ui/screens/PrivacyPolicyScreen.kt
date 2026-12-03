package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.AppConstants

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Privacy Policy") },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("privacy_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("privacy_policy_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "PocketLedger (${AppConstants.DEVELOPER_NAME})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Package: com.smarttools.pocketledger\nContact: ${AppConstants.CONTACT_EMAIL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Online Policy URL:\n${AppConstants.PRIVACY_POLICY_URL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("privacy_policy_url_text")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("PocketLedger Privacy Policy URL", AppConstants.PRIVACY_POLICY_URL)
                                    )
                                    onShowMessage("Privacy Policy URL copied.")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy URL", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(AppConstants.PRIVACY_POLICY_URL)
                                        )
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onShowMessage("Unable to open browser while offline or unavailable.")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("privacy_open_browser_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Online", maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                PolicySection(
                    title = "1. 100% Offline Local Storage",
                    body = "PocketLedger stores all your transactions, party ledger entries, monthly category budgets, and app preferences (currency and theme) locally on your device using Android Room Database and Preferences DataStore. The developer does not operate any remote servers, cloud accounts, or analytics databases, and never collects, views, or transmits your financial records."
                )
            }

            item {
                PolicySection(
                    title = "2. User-Initiated Exports & Backups",
                    body = "When you export a CSV spreadsheet, monthly or party PDF statement, or JSON backup, PocketLedger uses Android's Storage Access Framework (CreateDocument / OpenDocument). You choose the exact destination folder or app, and PocketLedger never requests broad storage permissions."
                )
            }

            item {
                PolicySection(
                    title = "3. Contacts & Device Permissions",
                    body = "PocketLedger never requests access to your device contacts, location, camera, microphone, or external storage. Party names and optional phone notes in the Credit & Debt book are entered manually by you."
                )
            }

            item {
                PolicySection(
                    title = "4. Advertising & Consent (Google AdMob + UMP)",
                    body = "PocketLedger uses Google AdMob to display banner and occasional interstitial advertisements when an internet connection is available, and uses Google's User Messaging Platform (UMP) SDK to gather and honor your privacy and consent choices where required by law. AdMob may process device identifiers or network signals according to Google's Privacy Policy."
                )
            }

            item {
                PolicySection(
                    title = "5. Children's Privacy",
                    body = "PocketLedger is a personal finance and ledger utility intended for general audiences and is not directed to children under 13. We do not knowingly collect personal information from children."
                )
            }

            item {
                PolicySection(
                    title = "6. Contact Us",
                    body = "If you have questions about this Privacy Policy, please contact ${AppConstants.DEVELOPER_NAME} at ${AppConstants.CONTACT_EMAIL}."
                )
            }
        }
    }
}

@Composable
private fun PolicySection(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
