package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.CurrencyCatalog
import com.example.DateFormatters
import com.example.data.local.LedgerDirection
import com.example.data.repository.PartySummary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCreditDebtSheet(
    parties: List<PartySummary>,
    currencyCode: String,
    onSave: (
        existingPartyId: Long?,
        newPartyName: String,
        newPartyPhoneNote: String,
        direction: LedgerDirection,
        amount: Double,
        note: String,
        timestamp: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPartyId by remember { mutableStateOf<Long?>(parties.firstOrNull()?.party?.id) }
    var createNewParty by remember { mutableStateOf(parties.isEmpty()) }
    var newPartyName by remember { mutableStateOf("") }
    var newPartyPhone by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(LedgerDirection.GAVE_CREDIT) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var timestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                text = "Quick Credit / Debt Entry",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = direction == LedgerDirection.GAVE_CREDIT,
                    onClick = { direction = LedgerDirection.GAVE_CREDIT },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("quick_ledger_gave")
                ) {
                    Text("Gave Credit (+)")
                }
                SegmentedButton(
                    selected = direction == LedgerDirection.RECEIVED_PAYMENT,
                    onClick = { direction = LedgerDirection.RECEIVED_PAYMENT },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("quick_ledger_received")
                ) {
                    Text("Received / Paid (-)")
                }
            }

            if (parties.isNotEmpty()) {
                Text(
                    text = "Select Party or Create New",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    parties.take(8).forEach { summary ->
                        val isSelected = !createNewParty && selectedPartyId == summary.party.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                createNewParty = false
                                selectedPartyId = summary.party.id
                            },
                            label = { Text(summary.party.name) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                    FilterChip(
                        selected = createNewParty,
                        onClick = {
                            createNewParty = true
                            selectedPartyId = null
                        },
                        label = { Text("+ New Party") }
                    )
                }
            }

            if (createNewParty) {
                OutlinedTextField(
                    value = newPartyName,
                    onValueChange = {
                        newPartyName = it
                        errorMessage = null
                    },
                    label = { Text("Party / Person Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_party_name_input")
                )
                OutlinedTextField(
                    value = newPartyPhone,
                    onValueChange = { newPartyPhone = it },
                    label = { Text("Phone Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val cleaned = input.filter { it.isDigit() || it == '.' }
                    if (cleaned.count { it == '.' } <= 1) {
                        amountText = cleaned
                        errorMessage = null
                    }
                },
                label = { Text("Amount ($currencyCode)") },
                prefix = { Text("$symbol ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_ledger_amount_input")
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Date: ${DateFormatters.formatDate(timestamp)}")
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val parsed = amountText.toDoubleOrNull()
                    if (parsed == null || parsed <= 0.0) {
                        errorMessage = "Enter a valid amount greater than 0."
                        return@Button
                    }
                    if (createNewParty && newPartyName.isBlank()) {
                        errorMessage = "Enter a party name."
                        return@Button
                    }
                    if (!createNewParty && selectedPartyId == null) {
                        errorMessage = "Please select or create a party."
                        return@Button
                    }
                    onSave(
                        if (createNewParty) null else selectedPartyId,
                        newPartyName,
                        newPartyPhone,
                        direction,
                        parsed,
                        noteText,
                        timestamp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("quick_ledger_save_button")
            ) {
                Text("Save Ledger Entry")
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
