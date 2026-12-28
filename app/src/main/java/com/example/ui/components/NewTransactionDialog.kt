package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun NewTransactionDialog(
    onDismiss: () -> Unit,
    onConfirm: (payee: String, narration: String, expenseAcc: String, assetAcc: String, amount: Double) -> Unit
) {
    var payee by remember { mutableStateOf("Target Supermarket") }
    var narration by remember { mutableStateOf("Groceries & Home Supplies") }
    var amountText by remember { mutableStateOf("45.20") }
    var expenseAcc by remember { mutableStateOf("Expenses:Food:Groceries") }
    var assetAcc by remember { mutableStateOf("Assets:Bank:Checking") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Beancount Directive",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = payee,
                    onValueChange = { payee = it },
                    label = { Text("Payee") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_payee")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text("Narration / Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_narration")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_amount")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = expenseAcc,
                    onValueChange = { expenseAcc = it },
                    label = { Text("Expense Account") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_expense_account")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = assetAcc,
                    onValueChange = { assetAcc = it },
                    label = { Text("Asset / Liability Account") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_asset_account")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    onConfirm(payee, narration, expenseAcc, assetAcc, amount)
                },
                modifier = Modifier.testTag("btn_confirm_add_txn")
            ) {
                Text("Append Directive")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}
