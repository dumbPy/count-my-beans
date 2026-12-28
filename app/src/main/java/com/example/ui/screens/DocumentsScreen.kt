package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MergeCandidate
import com.example.data.model.StatementDocument
import com.example.data.model.StatementTransaction
import com.example.ui.components.PdfStatementViewer
import com.example.ui.components.TransactionReconciliationModal
import com.example.ui.viewmodel.LedgerViewModel

@Composable
fun DocumentsScreen(
    viewModel: LedgerViewModel
) {
    val documents by viewModel.documents.collectAsState()
    val parsedLedger by viewModel.parsedLedger.collectAsState()

    val allAccounts = parsedLedger?.accounts?.map { it.name } ?: listOf(
        "Assets:Bank:Checking",
        "Assets:Bank:Savings",
        "Liabilities:CreditCard:HDFC",
        "Expenses:Food:Groceries"
    )

    var fullscreenDocument by remember { mutableStateOf<StatementDocument?>(null) }
    var selectedTransactionForModal by remember { mutableStateOf<StatementTransaction?>(null) }
    var currentCandidatesForModal by remember { mutableStateOf<List<MergeCandidate>>(emptyList()) }
    val folderExpanded = remember { mutableStateMapOf<String, Boolean>() }

    // Full Screen PDF Viewer Mode
    if (fullscreenDocument != null) {
        val currentDoc = fullscreenDocument!!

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
                    fullscreenDocument = viewModel.documents.value.firstOrNull { it.id == docId }
                },
                onBack = {
                    fullscreenDocument = null
                    selectedTransactionForModal = null
                },
                modifier = Modifier.fillMaxSize()
            )

            // Transaction Modal
            if (selectedTransactionForModal != null) {
                val txn = selectedTransactionForModal!!
                val docTxns = currentDoc.transactions
                val currentIndex = docTxns.indexOfFirst { it.id == txn.id }

                TransactionReconciliationModal(
                    transaction = txn,
                    documentFileName = currentDoc.fileName,
                    candidates = currentCandidatesForModal,
                    allAccounts = allAccounts,
                    onAcceptCandidate = { candidate ->
                        viewModel.reconcileDocumentTransaction(currentDoc.id, txn.id, candidate)
                        selectedTransactionForModal = null
                        fullscreenDocument = viewModel.documents.value.firstOrNull { it.id == currentDoc.id }
                    },
                    onKeepAsFixme = {
                        viewModel.markTransactionFixmeOrAccount(currentDoc.id, txn.id, "Expenses:FIXME", true)
                        selectedTransactionForModal = null
                        fullscreenDocument = viewModel.documents.value.firstOrNull { it.id == currentDoc.id }
                    },
                    onAssignAccount = { assignedAcc ->
                        viewModel.markTransactionFixmeOrAccount(currentDoc.id, txn.id, assignedAcc, false)
                        selectedTransactionForModal = null
                        fullscreenDocument = viewModel.documents.value.firstOrNull { it.id == currentDoc.id }
                    },
                    onDismiss = {
                        selectedTransactionForModal = null
                    },
                    onNavigatePrev = if (currentIndex > 0) {
                        {
                            val prev = docTxns[currentIndex - 1]
                            selectedTransactionForModal = prev
                            currentCandidatesForModal = viewModel.getCandidatesForTransaction(prev)
                        }
                    } else null,
                    onNavigateNext = if (currentIndex < docTxns.size - 1) {
                        {
                            val next = docTxns[currentIndex + 1]
                            selectedTransactionForModal = next
                            currentCandidatesForModal = viewModel.getCandidatesForTransaction(next)
                        }
                    } else null
                )
            }
        }
    } else {
        // Document Directory Tree View
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Option Documents Root Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = "Beancount Document Storage Tree",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Root option: option \"documents\" \"documents/\"\nFiles are organized in subdirectories matching the account hierarchy (e.g. documents/Assets/Bank/Checking/). Tap any statement to open the PDF viewer with clickable transaction bounding boxes.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Group documents by account hierarchy folder
            val groupedDocs = documents.groupBy { it.accountPath }

            items(groupedDocs.keys.toList()) { accountPath ->
                val docsInPath = groupedDocs[accountPath] ?: emptyList()
                val isExpanded = folderExpanded[accountPath] ?: true
                val folderPath = "documents/${accountPath.replace(":", "/")}/"

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { folderExpanded[accountPath] = !isExpanded }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                                contentDescription = "Toggle Folder"
                            )
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = "Folder",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folderPath,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                )
                                Text(
                                    text = "${docsInPath.size} files in folder",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                docsInPath.forEach { doc ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                fullscreenDocument = doc
                                            }
                                            .padding(vertical = 8.dp, horizontal = 8.dp)
                                            .testTag("doc_item_${doc.id}"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "PDF",
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.padding(end = 8.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = doc.fileName,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                                Text(
                                                    text = "${doc.totalPages} pages • ${doc.extractedCount} extracted directives (${doc.unreconciledCount} pending)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Fullscreen,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(end = 4.dp)
                                                )
                                                Text(
                                                    text = "Open PDF",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
