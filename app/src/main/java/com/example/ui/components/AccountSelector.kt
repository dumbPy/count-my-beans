package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSelector(
    selectedAccount: String,
    allAccounts: List<String>,
    onAccountSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Account Path",
    testTagPrefix: String = "account_selector"
) {
    var textFieldValue by remember(selectedAccount) {
        mutableStateOf(
            TextFieldValue(
                text = selectedAccount,
                selection = TextRange(selectedAccount.length)
            )
        )
    }
    var isFocused by remember { mutableStateOf(false) }

    // Standard top-level Beancount account prefixes
    val defaultTopLevels = remember { listOf("Assets", "Liabilities", "Expenses", "Equity", "Income") }

    val query = textFieldValue.text.trim()

    // Suggestions strictly computed from existing user ledger accounts
    val suggestions = remember(query, allAccounts) {
        if (query.isEmpty()) {
            defaultTopLevels
        } else {
            val prefixMatches = allAccounts.filter { it.startsWith(query, ignoreCase = true) }
            if (prefixMatches.isNotEmpty()) {
                val prefixDepth = query.split(":").size
                val nextLevels = prefixMatches.mapNotNull { acc ->
                    val parts = acc.split(":")
                    if (parts.size >= prefixDepth) {
                        parts.take(prefixDepth).joinToString(":")
                    } else null
                }.distinct()
                (nextLevels + prefixMatches).distinct()
            } else {
                allAccounts.filter { it.contains(query, ignoreCase = true) }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                textFieldValue = newValue
                onAccountSelected(newValue.text)
            },
            label = { Text(label) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (textFieldValue.text.isNotEmpty()) {
                    IconButton(onClick = {
                        textFieldValue = TextFieldValue("", TextRange.Zero)
                        onAccountSelected("")
                    }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused }
                .testTag("${testTagPrefix}_input"),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        // Clean suggestion chips directly without extra boilerplate text
        AnimatedVisibility(visible = suggestions.isNotEmpty() && (isFocused || textFieldValue.text.isNotBlank())) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    suggestions.take(10).forEach { suggestion ->
                        val isFullLeaf = allAccounts.contains(suggestion)

                        AssistChip(
                            onClick = {
                                val nextText = if (isFullLeaf) {
                                    suggestion
                                } else {
                                    if (suggestion.endsWith(":")) suggestion else "$suggestion:"
                                }
                                // Place cursor at the end
                                textFieldValue = TextFieldValue(
                                    text = nextText,
                                    selection = TextRange(nextText.length)
                                )
                                onAccountSelected(nextText)
                            },
                            label = {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (isFullLeaf) FontWeight.Bold else FontWeight.Normal
                                    )
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (isFullLeaf)
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                else
                                    MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.testTag("${testTagPrefix}_chip_$suggestion")
                        )
                    }
                }
            }
        }
    }
}
