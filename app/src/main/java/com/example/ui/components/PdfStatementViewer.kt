package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StatementDocument
import com.example.data.model.StatementTransaction

@Composable
fun PdfStatementViewer(
    document: StatementDocument,
    allAccounts: List<String>,
    onBBoxClick: (StatementTransaction) -> Unit,
    onRenameDocument: (docId: String, newName: String, newAccount: String) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isFullscreen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19))
            .padding(if (isFullscreen) 4.dp else 12.dp)
    ) {
        // Document Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_back_from_pdf_viewer")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }

                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Column {
                    Text(
                        text = document.fileName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "documents/${document.accountPath.replace(":", "/")}/",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8)
                        )
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showRenameDialog = true },
                    modifier = Modifier.testTag("btn_rename_document")
                ) {
                    Icon(
                        imageVector = Icons.Default.DriveFileRenameOutline,
                        contentDescription = "Rename Document",
                        tint = Color(0xFF38BDF8)
                    )
                }

                IconButton(
                    onClick = { isFullscreen = !isFullscreen },
                    modifier = Modifier.testTag("btn_toggle_fullscreen")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Toggle Fullscreen",
                        tint = Color.White
                    )
                }
            }
        }

        // Continuous Vertically Scrollable PDF Canvas
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1E293B))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val totalPages = document.totalPages.coerceAtLeast(1)

            items(totalPages) { pageIndex ->
                val pageNum = pageIndex + 1
                val pageTxns = document.transactions.filter { it.pageNum == pageNum }

                PdfSinglePageCanvas(
                    document = document,
                    pageNum = pageNum,
                    totalPages = totalPages,
                    pageTransactions = pageTxns,
                    onBBoxClick = onBBoxClick
                )
            }
        }
    }

    // Rename Document Dialog
    if (showRenameDialog) {
        var tempName by remember { mutableStateOf(document.fileName) }
        var tempAccount by remember { mutableStateOf(document.accountPath) }

        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = {
                Text("Rename & File Document")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Moves PDF and extracted beancount file to documents/<Account>/<FileName>:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column {
                        OutlinedTextField(
                            value = tempName,
                            onValueChange = { tempName = it },
                            label = { Text("Standardized PDF Filename") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (document.predictedFileName.isNotBlank() && tempName != document.predictedFileName) {
                            Spacer(modifier = Modifier.height(4.dp))
                            AssistChip(
                                onClick = { tempName = document.predictedFileName },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = document.predictedFileName,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF38BDF8)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = Color(0xFF38BDF8).copy(alpha = 0.12f)
                                )
                            )
                        }
                    }

                    AccountSelector(
                        selectedAccount = tempAccount,
                        allAccounts = allAccounts,
                        onAccountSelected = { tempAccount = it },
                        label = "Document Account Folder",
                        testTagPrefix = "rename_dialog_account"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameDocument(document.id, tempName, tempAccount)
                        showRenameDialog = false
                    }
                ) {
                    Text("Save & Move")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PdfSinglePageCanvas(
    document: StatementDocument,
    pageNum: Int,
    totalPages: Int,
    pageTransactions: List<StatementTransaction>,
    onBBoxClick: (StatementTransaction) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f) // Standard A4 / Letter paper proportion
            .shadow(12.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Bank of America Real Statement Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "Bank of America",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            color = Color(0xFFDC2626) // Bank of America Red
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Member FDIC • Equal Housing Lender",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF64748B),
                            fontSize = 8.sp
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Page $pageNum of $totalPages",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF64748B),
                            fontSize = 9.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0xFFCBD5E1), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Statement Account Metadata Block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Statement Start: 01-01-2026",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF334155)
                    )
                    Text(
                        text = "Statement End:   01-31-2026",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF334155)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Account No:   123456789",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Account Name: John Doe",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF334155)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFCBD5E1), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF1F5F9))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Date",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569),
                    modifier = Modifier.width(80.dp)
                )
                Text(
                    "Description",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "Amount (USD)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(85.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Tabular Transactions with Direct Bounding Box Highlights
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                pageTransactions.forEach { tx ->
                    val borderColor = if (tx.isReconciled) Color(0xFF10B981) else Color(0xFFFACC15)
                    val bgColor = if (tx.isReconciled) Color(0x1510B981) else Color(0x18FACC15)

                    // Bounding Box directly encasing the statement line item
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(bgColor)
                            .border(1.5.dp, borderColor, RoundedCornerShape(4.dp))
                            .clickable { onBBoxClick(tx) }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag("bbox_${tx.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tx.date,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.width(80.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.payee,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                                if (tx.narration.isNotBlank()) {
                                    Text(
                                        text = tx.narration,
                                        fontSize = 9.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }
                            Text(
                                text = String.format(java.util.Locale.US, "%.2f", tx.amount),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (tx.amount < 0) Color(0xFF059669) else Color(0xFF0F172A),
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(85.dp)
                            )
                        }
                    }
                }
            }

            // Statement Footer
            HorizontalDivider(color = Color(0xFFE2E8F0))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Bank of America, N.A. • P.O. Box 15284, Wilmington, DE 19850",
                fontSize = 8.sp,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
