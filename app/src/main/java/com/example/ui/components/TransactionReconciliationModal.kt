package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CandidateDiffLine
import com.example.data.model.MergeCandidate
import com.example.data.model.StatementTransaction
import com.example.engine.BeancountFormatter
import com.example.engine.BeancountReconciler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionReconciliationModal(
    transaction: StatementTransaction,
    documentFileName: String,
    candidates: List<MergeCandidate>,
    allAccounts: List<String>,
    onAcceptCandidate: (MergeCandidate) -> Unit,
    onKeepAsFixme: () -> Unit,
    onAssignAccount: (String) -> Unit,
    onDismiss: () -> Unit,
    onNavigateNext: (() -> Unit)? = null,
    onNavigatePrev: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isAlreadyReconciled = transaction.isReconciled

    val mergeCandidates = remember(candidates, isAlreadyReconciled) {
        if (isAlreadyReconciled) {
            // When already reconciled, candidates contains the exact attached directive (or candidate)
            candidates.filter { it.existingTransaction != null }
        } else {
            candidates.filter { it.existingTransaction != null }
        }
    }

    var customCounterAccount by remember(transaction) {
        mutableStateOf(if (transaction.predictedAccount.isNotBlank()) transaction.predictedAccount else "Expenses:FIXME")
    }

    var showAccountCompletion by remember { mutableStateOf(false) }

    val fixmeDiffLines = remember(transaction, customCounterAccount) {
        val pending = com.example.data.model.PendingTransaction(
            id = transaction.id,
            date = transaction.date,
            payee = transaction.payee,
            narration = transaction.narration,
            knownPosting = com.example.data.model.BeancountPosting(
                account = transaction.knownAccount,
                number = -transaction.amount,
                currency = transaction.currency
            ),
            predictedPosting = com.example.data.model.BeancountPosting(
                account = customCounterAccount,
                number = transaction.amount,
                currency = transaction.currency
            ),
            rawSourceText = "${transaction.payee} ${transaction.narration}".trim().ifEmpty { transaction.payee },
            pageNum = transaction.pageNum,
            bbox = transaction.bbox
        )
        val newTx = BeancountReconciler().buildNewTransaction(pending, customCounterAccount)
        val newTxStr = BeancountFormatter.formatTransaction(newTx)
        BeancountFormatter.computeDiff("", newTxStr)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Color(0xFF111116)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // If already reconciled, display only the single confirmed transaction
            if (isAlreadyReconciled) {
                if (mergeCandidates.isNotEmpty()) {
                    items(mergeCandidates.take(1)) { candidate ->
                        // Show in clean confirmed format (all white / attached directive)
                        val confirmedText = candidate.proposedMergedString.ifEmpty {
                            BeancountFormatter.formatTransaction(candidate.proposedMergedTransaction)
                        }
                        val plainLines = confirmedText.lines().filter { it.isNotBlank() }.map { line ->
                            CandidateDiffLine(
                                text = line,
                                isAdded = false,
                                isRemoved = false,
                                isHeader = !line.startsWith(" ")
                            )
                        }
                        BeancountWireframeCard(
                            diffLines = plainLines,
                            onClick = { /* Already confirmed */ },
                            testTag = "candidate_confirmed_${candidate.id}"
                        )
                    }
                } else {
                    // Fallback to display the confirmed directive
                    item {
                        val pending = com.example.data.model.PendingTransaction(
                            id = transaction.id,
                            date = transaction.date,
                            payee = transaction.payee,
                            narration = transaction.narration,
                            knownPosting = com.example.data.model.BeancountPosting(
                                account = transaction.knownAccount,
                                number = -transaction.amount,
                                currency = transaction.currency
                            ),
                            predictedPosting = com.example.data.model.BeancountPosting(
                                account = transaction.predictedAccount.ifBlank { "Expenses:FIXME" },
                                number = transaction.amount,
                                currency = transaction.currency
                            ),
                            rawSourceText = "${transaction.payee} ${transaction.narration}".trim().ifEmpty { transaction.payee },
                            pageNum = transaction.pageNum,
                            bbox = transaction.bbox
                        )
                        val confirmedTx = BeancountReconciler().buildNewTransaction(pending, transaction.predictedAccount.ifBlank { "Expenses:FIXME" })
                        val confirmedText = BeancountFormatter.formatTransaction(confirmedTx)
                        val plainLines = confirmedText.lines().filter { it.isNotBlank() }.map { line ->
                            CandidateDiffLine(
                                text = line,
                                isAdded = false,
                                isRemoved = false,
                                isHeader = !line.startsWith(" ")
                            )
                        }
                        BeancountWireframeCard(
                            diffLines = plainLines,
                            onClick = { /* Already confirmed */ },
                            testTag = "candidate_confirmed_single"
                        )
                    }
                }
            } else {
                // UNCONFIRMED TRANSACTION FLOW:
                // 1. Matched Merge Option Cards
                items(mergeCandidates) { candidate ->
                    BeancountWireframeCard(
                        diffLines = candidate.diffLines,
                        onClick = { onAcceptCandidate(candidate) },
                        testTag = "candidate_merge_${candidate.id}"
                    )
                }

                // 2. Independent / New Directive Option Card
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BeancountWireframeCard(
                            diffLines = fixmeDiffLines,
                            onClick = {
                                if (customCounterAccount == "Expenses:FIXME") {
                                    onKeepAsFixme()
                                } else {
                                    onAssignAccount(customCounterAccount)
                                }
                            },
                            trailingAction = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { showAccountCompletion = !showAccountCompletion }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Account",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (showAccountCompletion) "Hide" else "Change",
                                        fontSize = 11.sp,
                                        color = Color(0xFF38BDF8)
                                    )
                                }
                            },
                            testTag = "candidate_fixme_card"
                        )

                        // Account Completion Option
                        AnimatedVisibility(visible = showAccountCompletion) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF161622),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    AccountSelector(
                                        selectedAccount = customCounterAccount,
                                        allAccounts = allAccounts,
                                        onAccountSelected = { customCounterAccount = it },
                                        label = "Search / Choose Account Hierarchy",
                                        testTagPrefix = "fixme_account_selector"
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Button(
                                        onClick = {
                                            if (customCounterAccount == "Expenses:FIXME") {
                                                onKeepAsFixme()
                                            } else {
                                                onAssignAccount(customCounterAccount)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("btn_apply_fixme_custom")
                                    ) {
                                        Text("Apply Selection", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun BeancountWireframeCard(
    diffLines: List<CandidateDiffLine>,
    onClick: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1E1E26),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF333340)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            if (trailingAction != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    trailingAction()
                }
            }

            diffLines.forEach { diffLine ->
                val isAdded = diffLine.isAdded || diffLine.text.startsWith("+")
                val isRemoved = diffLine.isRemoved || diffLine.text.startsWith("-")
                val textColor = when {
                    isAdded -> Color(0xFF86EFAC)
                    isRemoved -> Color(0xFFF87171)
                    else -> Color.White
                }

                Text(
                    text = diffLine.text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = textColor,
                    fontWeight = if (diffLine.isHeader) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
