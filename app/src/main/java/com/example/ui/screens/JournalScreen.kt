package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BeancountLedger
import com.example.data.model.BeancountTransaction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    ledger: BeancountLedger?
) {
    if (ledger == null) return

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, CONFIRMED, UNCONFIRMED
    var editingTransaction by remember { mutableStateOf<BeancountTransaction?>(null) }

    val filteredTransactions = remember(ledger.transactions, searchQuery, selectedFilter) {
        ledger.transactions.filter { txn ->
            val matchesSearch = searchQuery.isBlank() ||
                    txn.payee.contains(searchQuery, ignoreCase = true) ||
                    txn.narration.contains(searchQuery, ignoreCase = true) ||
                    txn.postings.any { it.account.contains(searchQuery, ignoreCase = true) }

            val matchesFilter = when (selectedFilter) {
                "CONFIRMED" -> !txn.isUnconfirmed && txn.flag == "*"
                "UNCONFIRMED" -> txn.isUnconfirmed || txn.flag == "!"
                else -> true
            }

            matchesSearch && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Search TextField
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search payee, narration, or account...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_journal_search"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = "Filter",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FilterChip(
                selected = selectedFilter == "ALL",
                onClick = { selectedFilter = "ALL" },
                label = { Text("All (${ledger.transactions.size})") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.testTag("chip_journal_all")
            )

            FilterChip(
                selected = selectedFilter == "CONFIRMED",
                onClick = { selectedFilter = "CONFIRMED" },
                label = { Text("Confirmed (*)") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.testTag("chip_journal_confirmed")
            )

            FilterChip(
                selected = selectedFilter == "UNCONFIRMED",
                onClick = { selectedFilter = "UNCONFIRMED" },
                label = { Text("Unconfirmed (!)") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFEE2E2)),
                modifier = Modifier.testTag("chip_journal_unconfirmed")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Transaction List
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredTransactions, key = { it.id }) { txn ->
                JournalItemCard(
                    transaction = txn,
                    onClick = { editingTransaction = txn }
                )
            }
        }
    }

    // Journal Entry Bottom Sheet Editor
    if (editingTransaction != null) {
        JournalEditorSheet(
            transaction = editingTransaction!!,
            onDismiss = { editingTransaction = null }
        )
    }
}

@Composable
fun JournalItemCard(
    transaction: BeancountTransaction,
    onClick: () -> Unit
) {
    val isUnconfirmed = transaction.isUnconfirmed || transaction.flag == "!"
    val cardBorder = if (isUnconfirmed) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant
    val statusBg = if (isUnconfirmed) Color(0xFFFEF3C7) else Color(0xFFD1FAE5)
    val statusTint = if (isUnconfirmed) Color(0xFFD97706) else Color(0xFF059669)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isUnconfirmed) "! UNCONFIRMED" else "* CONFIRMED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = statusTint,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = transaction.date,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val hasMetadata = transaction.postings.any { it.metadata?.document != null }
                if (hasMetadata) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "Document Attached",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(
                            text = "PDF Meta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val title = transaction.payee.ifEmpty { transaction.narration.ifEmpty { "Transaction Entry" } }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )

            if (transaction.payee.isNotEmpty() && transaction.narration.isNotEmpty()) {
                Text(
                    text = transaction.narration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(6.dp))

            // Postings list preview
            transaction.postings.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = p.account,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${String.format("%.2f", p.number ?: 0.0)} ${p.currency}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                if (p.metadata?.document != null) {
                    Text(
                        text = "  📄 ${p.metadata.document} (p. ${p.metadata.pageNum ?: 1}, bbox: ${p.metadata.bbox?.toNormalizedArray()})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalEditorSheet(
    transaction: BeancountTransaction,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Beancount Journal Entry Inspector",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Entry",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${transaction.date} ${transaction.flag} \"${transaction.payee}\" \"${transaction.narration}\"",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    transaction.postings.forEach { p ->
                        Text(
                            text = "  ${p.account}     ${p.number} ${p.currency}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                        p.metadata?.let { meta ->
                            meta.sourceDesc?.let { Text("    source_desc: \"$it\"", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)) }
                            meta.document?.let { Text("    document: \"$it\"", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)) }
                            meta.pageNum?.let { Text("    page_num: $it", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp)) }
                            meta.bbox?.let { Text("    bbox: [${it.ymin}, ${it.xmin}, ${it.ymax}, ${it.xmax}]", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFD97706))) }
                            meta.duplicateSource?.let { Text("    duplicate_source: $it", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFDC2626))) }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close Inspector")
            }
        }
    }
}
