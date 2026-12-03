package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.CurrencyCatalog
import com.example.DateFormatters
import com.example.data.local.LedgerDirection
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.PartyEntity
import com.example.data.repository.LedgerEntryWithRunningBalance
import com.example.data.repository.PartySummary
import com.example.export.PdfExporter
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PocketDatePickerDialog
import com.example.ui.theme.FinanceColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyDetailScreen(
    partySummary: PartySummary?,
    entries: List<LedgerEntryWithRunningBalance>,
    currencyCode: String,
    onNavigateBack: () -> Unit,
    onUpdateParty: (PartyEntity, String, String, String) -> Unit,
    onDeleteParty: (PartyEntity) -> Unit,
    onSaveEntry: (
        existingEntry: LedgerEntryEntity?,
        partyId: Long,
        direction: LedgerDirection,
        amount: Double,
        note: String,
        timestamp: Long
    ) -> Unit,
    onDeleteEntry: (LedgerEntryEntity) -> Unit,
    onSettleBalance: (PartySummary) -> Unit,
    onExportPartyPdf: suspend (android.net.Uri, PartySummary, List<LedgerEntryWithRunningBalance>) -> Result<String>,
    onShowMessage: (String) -> Unit,
    onCompletedExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditPartyDialog by remember { mutableStateOf(false) }
    var showDeletePartyConfirm by remember { mutableStateOf(false) }
    var showSettleConfirm by remember { mutableStateOf(false) }
    var entryEditorState by remember { mutableStateOf<Pair<LedgerDirection, LedgerEntryEntity?>?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<LedgerEntryEntity?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val summary = partySummary
        if (uri != null && summary != null) {
            scope.launch {
                onExportPartyPdf(uri, summary, entries)
                    .onSuccess { msg ->
                        onShowMessage(msg)
                        onCompletedExport()
                    }
                    .onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "Failed to export party PDF.")
                    }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = partySummary?.party?.name ?: "Party Ledger",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val phoneNote = partySummary?.party?.phoneNote.orEmpty()
                    if (phoneNote.isNotBlank()) {
                        Text(
                            text = phoneNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("party_detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (partySummary != null) {
                    IconButton(onClick = { showEditPartyDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit party")
                    }
                    IconButton(onClick = { showDeletePartyConfirm = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete party",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        )

        if (partySummary == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    title = "Party not found",
                    subtitle = "This party may have been deleted."
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("party_detail_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Balance Summary Card
            item {
                val net = partySummary.netBalance
                val statusLabel = when {
                    net > 0.005 -> "You Will Get"
                    net < -0.005 -> "You Will Give"
                    else -> "All Settled"
                }
                val accentColor = when {
                    net > 0.005 -> FinanceColors.income
                    net < -0.005 -> FinanceColors.expense
                    else -> MaterialTheme.colorScheme.primary
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor
                                )
                                Text(
                                    text = CurrencyCatalog.format(abs(net), currencyCode),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = accentColor
                                )
                            }
                            if (abs(net) > 0.005) {
                                FilledTonalButton(
                                    onClick = { showSettleConfirm = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("party_settle_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Settle")
                                }
                            }
                        }

                        if (partySummary.party.note.isNotBlank()) {
                            Text(
                                text = partySummary.party.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Total Gave (+)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CurrencyCatalog.format(partySummary.totalGave, currencyCode),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = FinanceColors.income
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Total Received (-)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CurrencyCatalog.format(partySummary.totalReceived, currencyCode),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = FinanceColors.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons: Gave Credit / Received / Share / PDF
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { entryEditorState = LedgerDirection.GAVE_CREDIT to null },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("party_gave_credit_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gave (+)", maxLines = 1)
                        }
                        Button(
                            onClick = { entryEditorState = LedgerDirection.RECEIVED_PAYMENT to null },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("party_received_button")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Received (-)", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = PdfExporter.buildPartyShareText(partySummary, entries, currencyCode)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "PocketLedger Statement - ${partySummary.party.name}")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Party Summary"))
                                }.onFailure {
                                    onShowMessage("No share app available.")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("party_share_summary_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Summary", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val safeName = partySummary.party.name.replace(Regex("[^A-Za-z0-9_-]"), "_")
                                pdfLauncher.launch("PocketLedger_${safeName}.pdf")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("party_export_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export PDF", maxLines = 1)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Chronological History (${entries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No entries yet",
                        subtitle = "Record when you give credit (+) or receive payment (-) to track running balance."
                    )
                }
            } else {
                items(
                    items = entries,
                    key = { it.entry.id }
                ) { item ->
                    LedgerEntryRow(
                        item = item,
                        currencyCode = currencyCode,
                        onEdit = { entryEditorState = item.entry.direction to item.entry },
                        onDelete = { pendingDeleteEntry = item.entry }
                    )
                }
            }
        }
    }

    if (showEditPartyDialog && partySummary != null) {
        PartyEditorDialog(
            existingParty = partySummary.party,
            onSave = { name, phone, note ->
                onUpdateParty(partySummary.party, name, phone, note)
                showEditPartyDialog = false
            },
            onDismiss = { showEditPartyDialog = false }
        )
    }

    if (showDeletePartyConfirm && partySummary != null) {
        ConfirmActionDialog(
            title = "Delete Party?",
            message = "Delete ${partySummary.party.name} and all ${entries.size} ledger entries? This cannot be undone.",
            onConfirm = {
                showDeletePartyConfirm = false
                onDeleteParty(partySummary.party)
            },
            onDismiss = { showDeletePartyConfirm = false }
        )
    }

    if (showSettleConfirm && partySummary != null) {
        ConfirmActionDialog(
            title = "Mark Balance Settled?",
            message = "Record a balancing entry of ${CurrencyCatalog.format(abs(partySummary.netBalance), currencyCode)} to settle ${partySummary.party.name}'s balance to zero?",
            confirmLabel = "Mark Settled",
            isDestructive = false,
            onConfirm = {
                showSettleConfirm = false
                onSettleBalance(partySummary)
            },
            onDismiss = { showSettleConfirm = false }
        )
    }

    pendingDeleteEntry?.let { entry ->
        ConfirmActionDialog(
            title = "Delete Entry?",
            message = "Delete this ${CurrencyCatalog.format(entry.amount, currencyCode)} entry?",
            onConfirm = {
                onDeleteEntry(entry)
                pendingDeleteEntry = null
            },
            onDismiss = { pendingDeleteEntry = null }
        )
    }

    entryEditorState?.let { (initialDir, editingEntry) ->
        if (partySummary != null) {
            LedgerEntryEditorSheet(
                initialDirection = initialDir,
                editingEntry = editingEntry,
                currencyCode = currencyCode,
                onSave = { direction, amount, note, timestamp ->
                    onSaveEntry(
                        editingEntry,
                        partySummary.party.id,
                        direction,
                        amount,
                        note,
                        timestamp
                    )
                    entryEditorState = null
                },
                onDismiss = { entryEditorState = null }
            )
        }
    }
}

@Composable
private fun LedgerEntryRow(
    item: LedgerEntryWithRunningBalance,
    currencyCode: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val entry = item.entry
    val isGave = entry.direction == LedgerDirection.GAVE_CREDIT
    val amountColor = if (isGave) FinanceColors.income else FinanceColors.expense

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_entry_${entry.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .background(amountColor, MaterialTheme.shapes.small)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isGave) "Gave Credit (+)" else "Received / Paid (-)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = amountColor
                )
                Text(
                    text = buildString {
                        append(DateFormatters.formatDate(entry.timestamp))
                        if (entry.note.isNotBlank()) {
                            append(" • ")
                            append(entry.note)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Bal: ${CurrencyCatalog.format(item.runningBalanceAfter, currencyCode, includeSign = true)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyCatalog.format(entry.amount, currencyCode),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit entry",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete entry",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerEntryEditorSheet(
    initialDirection: LedgerDirection,
    editingEntry: LedgerEntryEntity?,
    currencyCode: String,
    onSave: (LedgerDirection, Double, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var direction by remember { mutableStateOf(editingEntry?.direction ?: initialDirection) }
    var amountText by remember {
        mutableStateOf(
            editingEntry?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var note by remember { mutableStateOf(editingEntry?.note ?: "") }
    var timestamp by remember { mutableLongStateOf(editingEntry?.timestamp ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val symbol = CurrencyCatalog.findByCode(currencyCode).symbol

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingEntry == null) "New Ledger Entry" else "Edit Ledger Entry",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = direction == LedgerDirection.GAVE_CREDIT,
                    onClick = { direction = LedgerDirection.GAVE_CREDIT },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Gave Credit (+)")
                }
                SegmentedButton(
                    selected = direction == LedgerDirection.RECEIVED_PAYMENT,
                    onClick = { direction = LedgerDirection.RECEIVED_PAYMENT },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Received / Paid (-)")
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val cleaned = input.filter { it.isDigit() || it == '.' }
                    if (cleaned.count { it == '.' } <= 1) {
                        amountText = cleaned
                        errorText = null
                    }
                },
                label = { Text("Amount ($currencyCode)") },
                prefix = { Text("$symbol ") },
                isError = errorText != null,
                supportingText = errorText?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_amount_input")
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Date: ${DateFormatters.formatDate(timestamp)}")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_note_input")
            )

            Button(
                onClick = {
                    val parsed = amountText.toDoubleOrNull()
                    if (parsed == null || parsed <= 0.0) {
                        errorText = "Enter a valid amount greater than 0"
                        return@Button
                    }
                    onSave(direction, parsed, note, timestamp)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("entry_save_button")
            ) {
                Text(if (editingEntry == null) "Save Entry" else "Update Entry")
            }
        }
    }

    if (showDatePicker) {
        PocketDatePickerDialog(
            initialTimestamp = timestamp,
            onDateSelected = {
                timestamp = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
