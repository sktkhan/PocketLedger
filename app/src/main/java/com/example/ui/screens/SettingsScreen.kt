package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.CurrencyCatalog
import com.example.DateFormatters
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.UserPreferences
import com.example.ui.components.ConfirmActionDialog
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    isPrivacyOptionsRequired: Boolean,
    onSelectCurrency: (String) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onExportCsv: suspend (Uri) -> Result<String>,
    onExportMonthlyPdf: suspend (Uri, Int, Int) -> Result<String>,
    onExportBackupJson: suspend (Uri) -> Result<String>,
    onRestoreBackupJson: suspend (Uri) -> Result<String>,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenAdPrivacyOptions: () -> Unit,
    onShowMessage: (String) -> Unit,
    onCompletedExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPdfMonthDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val (curYear, curMonth) = remember { DateFormatters.currentYearMonth() }
    var pdfYear by remember { mutableIntStateOf(curYear) }
    var pdfMonth by remember { mutableIntStateOf(curMonth) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onExportCsv(uri)
                    .onSuccess { msg ->
                        onShowMessage(msg)
                        onCompletedExport()
                    }
                    .onFailure { onShowMessage(it.localizedMessage ?: "CSV export failed.") }
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onExportMonthlyPdf(uri, pdfYear, pdfMonth)
                    .onSuccess { msg ->
                        onShowMessage(msg)
                        onCompletedExport()
                    }
                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF export failed.") }
            }
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onExportBackupJson(uri)
                    .onSuccess { onShowMessage(it) }
                    .onFailure { onShowMessage(it.localizedMessage ?: "Backup export failed.") }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings & Backup",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Preferences, Offline Exports & Privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Appearance & Currency
        item {
            SettingsGroup(title = "Preferences") {
                val curOption = CurrencyCatalog.findByCode(preferences.currencyCode)
                SettingsRow(
                    icon = Icons.Rounded.CurrencyExchange,
                    title = "Currency",
                    subtitle = "${curOption.code} (${curOption.symbol}) — ${curOption.name}",
                    onClick = { showCurrencyDialog = true },
                    testTag = "settings_currency_row"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.DarkMode,
                    title = "Theme",
                    subtitle = preferences.themeMode.label,
                    onClick = { showThemeDialog = true },
                    testTag = "settings_theme_row"
                )
            }
        }

        // Exports & Backups
        item {
            SettingsGroup(title = "Exports & Offline Backup") {
                SettingsRow(
                    icon = Icons.Rounded.Description,
                    title = "Export All Transactions (CSV)",
                    subtitle = "Save spreadsheet-compatible CSV via Storage Access Framework",
                    onClick = { csvLauncher.launch("PocketLedger_Transactions.csv") },
                    testTag = "settings_export_csv_row"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.PictureAsPdf,
                    title = "Export Monthly Statement (PDF)",
                    subtitle = "Generate an A4 statement PDF for any month",
                    onClick = { showPdfMonthDialog = true },
                    testTag = "settings_export_pdf_row"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Backup,
                    title = "Backup Data (JSON)",
                    subtitle = "Export all transactions, parties, ledger entries & budgets",
                    onClick = { backupLauncher.launch("PocketLedger_Backup.json") },
                    testTag = "settings_backup_json_row"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Restore,
                    title = "Restore Data (JSON)",
                    subtitle = "Validate and restore a PocketLedger backup file",
                    onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                    testTag = "settings_restore_json_row"
                )
            }
        }

        // Privacy & Legal
        item {
            SettingsGroup(title = "Privacy & Legal") {
                SettingsRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "Read full offline privacy notice & online policy link",
                    onClick = onOpenPrivacyPolicy,
                    testTag = "settings_privacy_policy_row"
                )
                if (isPrivacyOptionsRequired) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Shield,
                        title = "Ad Privacy Preferences",
                        subtitle = "Manage your Google UMP consent choices",
                        onClick = onOpenAdPrivacyOptions,
                        testTag = "settings_ad_privacy_row"
                    )
                }
            }
        }

        // App Version Footer
        item {
            Text(
                text = "PocketLedger v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("settings_version_footer")
            )
        }
    }

    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            title = { Text("Select Currency") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(CurrencyCatalog.supportedCurrencies) { option ->
                        val selected = option.code == preferences.currencyCode
                        ListItem(
                            headlineContent = { Text("${option.code} (${option.symbol})") },
                            supportingContent = { Text(option.name) },
                            trailingContent = {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            modifier = Modifier
                                .clickable {
                                    onSelectCurrency(option.code)
                                    showCurrencyDialog = false
                                }
                                .testTag("currency_option_${option.code}")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCurrencyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("App Theme") },
            text = {
                Column {
                    AppThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectTheme(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp)
                                .testTag("theme_option_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = preferences.themeMode == mode,
                                onClick = {
                                    onSelectTheme(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    if (showPdfMonthDialog) {
        AlertDialog(
            onDismissRequest = { showPdfMonthDialog = false },
            title = { Text("Select Statement Month") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, pdfYear)
                                set(Calendar.MONTH, pdfMonth)
                                add(Calendar.MONTH, -1)
                            }
                            pdfYear = cal.get(Calendar.YEAR)
                            pdfMonth = cal.get(Calendar.MONTH)
                        }
                    ) { Text("< Prev") }

                    Text(
                        text = DateFormatters.formatMonthYear(pdfYear, pdfMonth),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    TextButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, pdfYear)
                                set(Calendar.MONTH, pdfMonth)
                                add(Calendar.MONTH, 1)
                            }
                            pdfYear = cal.get(Calendar.YEAR)
                            pdfMonth = cal.get(Calendar.MONTH)
                        }
                    ) { Text("Next >") }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPdfMonthDialog = false
                        val safeMonth = DateFormatters.formatMonthYear(pdfYear, pdfMonth).replace(" ", "_")
                        pdfLauncher.launch("PocketLedger_${safeMonth}.pdf")
                    }
                ) { Text("Export PDF") }
            },
            dismissButton = {
                TextButton(onClick = { showPdfMonthDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        ConfirmActionDialog(
            title = "Restore Backup?",
            message = "Restoring this JSON backup will replace your current transactions, parties, ledger entries, and budgets. Continue?",
            confirmLabel = "Restore",
            isDestructive = true,
            onConfirm = {
                pendingRestoreUri = null
                scope.launch {
                    onRestoreBackupJson(uri)
                        .onSuccess { onShowMessage(it) }
                        .onFailure { onShowMessage(it.localizedMessage ?: "Restore failed.") }
                }
            },
            onDismiss = { pendingRestoreUri = null }
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
