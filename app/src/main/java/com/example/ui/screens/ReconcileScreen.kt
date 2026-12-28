package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.example.data.model.MergeCandidate
import com.example.data.model.StatementTransaction
import com.example.ui.components.PdfStatementViewer
import com.example.ui.components.TransactionReconciliationModal
import com.example.ui.viewmodel.LedgerViewModel

@Composable
fun ReconcileScreen(
    viewModel: LedgerViewModel
) {
    val documents by viewModel.documents.collectAsState()
    val parsedLedger by viewModel.parsedLedger.collectAsState()
    val activeViewingDoc by viewModel.activeViewingDocument.collectAsState()

    val allAccounts = parsedLedger?.accounts?.map { it.name }?.ifEmpty { null } ?: listOf(
        "Assets:BofA:Checking",
        "Assets:BofA:Savings",
        "Expenses:Coffee",
        "Expenses:Groceries",
        "Expenses:Transport",
        "Expenses:FIXME",
        "Equity:OpeningBalances"
    )

    var selectedTransactionForModal by remember { mutableStateOf<StatementTransaction?>(null) }
    var currentCandidatesForModal by remember { mutableStateOf<List<MergeCandidate>>(emptyList()) }

    if (activeViewingDoc != null) {
        val currentDoc = activeViewingDoc!!

        Box(modifier = Modifier.fillMaxSize()) {
            PdfStatementViewer(
                document = currentDoc,
                allAccounts = allAccounts,
                onBBoxClick = { txn ->
                    selectedTransactionForModal = txn
                    currentCandidatesForModal = viewModel.getCandidatesForTransaction(txn)
                },
                onRenameDocument = { docId, newName, newAccount ->
                    viewModel.renameAndFileDocument(docId, newName, newAccount)
                },
                onBack = {
                    viewModel.selectViewingDocument(null)
                    selectedTransactionForModal = null
                },
                modifier = Modifier.fillMaxSize()
            )

            if (selectedTransactionForModal != null) {
                val txn = selectedTransactionForModal!!

                TransactionReconciliationModal(
                    transaction = txn,
                    documentFileName = currentDoc.fileName,
                    candidates = currentCandidatesForModal,
                    allAccounts = allAccounts,
                    onAcceptCandidate = { candidate ->
                        viewModel.reconcileDocumentTransaction(currentDoc.id, txn.id, candidate)
                        selectedTransactionForModal = null
                    },
                    onKeepAsFixme = {
                        viewModel.markTransactionFixmeOrAccount(currentDoc.id, txn.id, "Expenses:FIXME", true)
                        selectedTransactionForModal = null
                    },
                    onAssignAccount = { assignedAcc ->
                        viewModel.markTransactionFixmeOrAccount(currentDoc.id, txn.id, assignedAcc, false)
                        selectedTransactionForModal = null
                    },
                    onDismiss = {
                        selectedTransactionForModal = null
                    }
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(documents) { doc ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            viewModel.selectViewingDocument(doc)
                        }
                        .testTag("doc_card_${doc.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.fileName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "documents/${doc.accountPath.replace(":", "/")}/",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
