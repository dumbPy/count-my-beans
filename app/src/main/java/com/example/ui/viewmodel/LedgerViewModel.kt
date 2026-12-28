package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BeancountLedger
import com.example.data.model.BeancountPosting
import com.example.data.model.BeancountTransaction
import com.example.data.model.BoundingBox
import com.example.data.model.BridgeExecutionLog
import com.example.data.model.MergeCandidate
import com.example.data.model.PendingTransaction
import com.example.data.model.StatementDocument
import com.example.data.model.StatementTransaction
import com.example.data.sample.SampleLedgers
import com.example.engine.BeancountEngine
import com.example.engine.BeancountFormatter
import com.example.engine.BeancountReconciler
import com.example.engine.OpenRouterIngestionService
import com.example.engine.PythonBridgeSimulator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class LedgerViewModel : ViewModel() {

    private val _rawText = MutableStateFlow(SampleLedgers.MINIMAL_2_ACCOUNT_1_TXN)
    val rawText: StateFlow<String> = _rawText.asStateFlow()

    private val _parsedLedger = MutableStateFlow<BeancountLedger?>(null)
    val parsedLedger: StateFlow<BeancountLedger?> = _parsedLedger.asStateFlow()

    private val _selectedPreset = MutableStateFlow("MINIMAL")
    val selectedPreset: StateFlow<String> = _selectedPreset.asStateFlow()

    private val _bridgeLogs = MutableStateFlow<List<BridgeExecutionLog>>(emptyList())
    val bridgeLogs: StateFlow<List<BridgeExecutionLog>> = _bridgeLogs.asStateFlow()

    private val _isProcessingAi = MutableStateFlow(false)
    val isProcessingAi: StateFlow<Boolean> = _isProcessingAi.asStateFlow()

    // API Config State
    private val _apiBaseUrl = MutableStateFlow("https://openrouter.ai/api/v1")
    val apiBaseUrl: StateFlow<String> = _apiBaseUrl.asStateFlow()

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _selectedModel = MutableStateFlow("google/gemini-2.5-flash")
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    // PDF Password Manager State
    private val _pdfPasswords = MutableStateFlow<List<com.example.data.model.PdfPassword>>(
        listOf(
            com.example.data.model.PdfPassword("1", "Default Bank Pass", "123456"),
            com.example.data.model.PdfPassword("2", "HDFC May Statement", "HDFC2026")
        )
    )
    val pdfPasswords: StateFlow<List<com.example.data.model.PdfPassword>> = _pdfPasswords.asStateFlow()

    // Native Reconciler State
    private val reconciler = BeancountReconciler()
    private val ingestionService = OpenRouterIngestionService()

    private val _pendingTransaction = MutableStateFlow<PendingTransaction?>(null)
    val pendingTransaction: StateFlow<PendingTransaction?> = _pendingTransaction.asStateFlow()

    private val _reconciliationCandidates = MutableStateFlow<List<MergeCandidate>>(emptyList())
    val reconciliationCandidates: StateFlow<List<MergeCandidate>> = _reconciliationCandidates.asStateFlow()

    // Document-Centric Storage & Reconciliation State
    private val _documents = MutableStateFlow<List<StatementDocument>>(emptyList())
    val documents: StateFlow<List<StatementDocument>> = _documents.asStateFlow()

    private val _activeViewingDocument = MutableStateFlow<StatementDocument?>(null)
    val activeViewingDocument: StateFlow<StatementDocument?> = _activeViewingDocument.asStateFlow()

    init {
        loadPreset("MINIMAL")
        initSampleDocuments()
    }

    private fun initSampleDocuments() {
        val doc1 = StatementDocument(
            id = "doc-bofa-01",
            originalFileName = "bofa_checking_jan.pdf",
            fileName = "2026-01-31.bofa_checking_jan.pdf",
            predictedFileName = "2026-01-31.bofa_checking_jan.pdf",
            accountPath = "Assets:BofA:Checking",
            predictedAccountPath = "Assets:BofA:Checking",
            date = "2026-01-31",
            totalPages = 1,
            isUnlocked = true,
            isRenamed = true,
            transactions = listOf(
                StatementTransaction(
                    id = "tx-1",
                    date = "2026-01-12",
                    payee = "STARBUCKS STORE #10423",
                    narration = "Mobile Order Seattle WA",
                    amount = 5.75,
                    currency = "USD",
                    knownAccount = "Assets:BofA:Checking",
                    predictedAccount = "Expenses:Coffee",
                    pageNum = 1,
                    bbox = BoundingBox(180, 40, 220, 960),
                    isReconciled = false,
                    isFixme = false
                ),
                StatementTransaction(
                    id = "tx-2",
                    date = "2026-01-15",
                    payee = "ONLINE BANKING TRANSFER FROM SAV 9876",
                    narration = "Transfer to Checking",
                    amount = -250.00,
                    currency = "USD",
                    knownAccount = "Assets:BofA:Checking",
                    predictedAccount = "Assets:BofA:Savings",
                    pageNum = 1,
                    bbox = BoundingBox(240, 40, 280, 960),
                    isReconciled = false,
                    isFixme = false
                ),
                StatementTransaction(
                    id = "tx-3",
                    date = "2026-01-20",
                    payee = "TARGET STORE T-1284",
                    narration = "POS Purchase San Jose CA",
                    amount = 84.50,
                    currency = "USD",
                    knownAccount = "Assets:BofA:Checking",
                    predictedAccount = "Expenses:Groceries",
                    pageNum = 1,
                    bbox = BoundingBox(300, 40, 340, 960),
                    isReconciled = false,
                    isFixme = false
                ),
                StatementTransaction(
                    id = "tx-4",
                    date = "2026-01-28",
                    payee = "UBER TRIP HELP.UBER.COM",
                    narration = "Rideshare Transit San Jose",
                    amount = 24.30,
                    currency = "USD",
                    knownAccount = "Assets:BofA:Checking",
                    predictedAccount = "Expenses:Transport",
                    pageNum = 1,
                    bbox = BoundingBox(360, 40, 400, 960),
                    isReconciled = false,
                    isFixme = false
                )
            )
        )

        _documents.value = listOf(doc1)
    }

    fun loadPreset(presetKey: String) {
        _selectedPreset.value = presetKey
        val text = when (presetKey) {
            "MINIMAL" -> SampleLedgers.MINIMAL_2_ACCOUNT_1_TXN
            "HOUSEHOLD" -> SampleLedgers.HOUSEHOLD_LEDGER
            else -> _rawText.value
        }
        _rawText.value = text
        reparseLedger(text, "Loaded $presetKey Preset")
    }

    fun updateRawText(newContent: String) {
        _rawText.value = newContent
        reparseLedger(newContent, "User Raw Text Edit")
    }

    private fun reparseLedger(content: String, triggerSource: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val name = when (_selectedPreset.value) {
                "MINIMAL" -> "Minimal 2-Account Ledger"
                "HOUSEHOLD" -> "Household Financial Ledger"
                else -> "Custom Beancount Ledger"
            }
            val ledger = BeancountEngine.parseLedger(name, content)
            _parsedLedger.value = ledger

            val log = PythonBridgeSimulator.simulateLoadLedger(ledger)
            _bridgeLogs.value = listOf(log) + _bridgeLogs.value.take(20)
        }
    }

    fun appendTransaction(
        payee: String,
        narration: String,
        expenseAcc: String,
        assetAcc: String,
        amount: Double,
        currency: String = "USD"
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val newDirective = BeancountEngine.formatNewDirective(
                date = dateStr,
                payee = payee,
                narration = narration,
                expenseAccount = expenseAcc,
                assetOrLiabilityAccount = assetAcc,
                amount = amount,
                currency = currency
            )

            val updatedText = _rawText.value + newDirective
            _rawText.value = updatedText
            reparseLedger(updatedText, "Appended Transaction Directive")
        }
    }

    fun setApiBaseUrl(url: String) {
        _apiBaseUrl.value = url
    }

    fun setApiKey(key: String) {
        _apiKey.value = key
    }

    fun setSelectedModel(model: String) {
        _selectedModel.value = model
    }

    fun addPdfPassword(name: String, value: String) {
        if (name.isBlank() || value.isBlank()) return
        val newEntry = com.example.data.model.PdfPassword(
            id = UUID.randomUUID().toString(),
            name = name,
            passwordMasked = value
        )
        _pdfPasswords.value = _pdfPasswords.value + newEntry
    }

    fun removePdfPassword(id: String) {
        _pdfPasswords.value = _pdfPasswords.value.filterNot { it.id == id }
    }

    fun selectViewingDocument(doc: StatementDocument?) {
        _activeViewingDocument.value = doc
    }

    // Ingest Multiple Selected Statement Files with AI Account & Filename Prediction
    fun ingestStatementFiles(fileNames: List<String>, sampleNarrative: String) {
        viewModelScope.launch(Dispatchers.Default) {
            _isProcessingAi.value = true
            val startTime = System.currentTimeMillis()
            try {
                val currentAccounts = _parsedLedger.value?.accounts?.map { it.name } ?: listOf(
                    "Assets:Bank:Checking",
                    "Assets:Bank:Savings",
                    "Expenses:Food:Groceries",
                    "Expenses:Food:Restaurants",
                    "Liabilities:CreditCard:HDFC"
                )

                val newDocs = mutableListOf<StatementDocument>()
                for (fn in fileNames) {
                    val extractedDoc = ingestionService.extractStatementDocument(
                        fileName = fn,
                        rawInputText = sampleNarrative,
                        activeAccounts = currentAccounts,
                        baseUrl = _apiBaseUrl.value,
                        apiKey = _apiKey.value,
                        modelName = _selectedModel.value
                    )
                    newDocs.add(extractedDoc)
                }

                _documents.value = newDocs + _documents.value.filterNot { existing ->
                    fileNames.contains(existing.originalFileName) || fileNames.contains(existing.fileName)
                }

                val elapsed = System.currentTimeMillis() - startTime
                val log = BridgeExecutionLog(
                    id = UUID.randomUUID().toString(),
                    timestamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()),
                    action = "beancount.ai.extract_statement_documents()",
                    requestPayload = "Files: ${fileNames.joinToString(", ")}",
                    responsePayload = "Extracted ${newDocs.size} documents, mapped to accounts & predicted file names",
                    latencyMs = elapsed,
                    status = "AI EXTRACTION COMPLETE (${newDocs.sumOf { it.transactions.size }} Txns)",
                    memoryUsageMb = 1.15
                )
                _bridgeLogs.value = listOf(log) + _bridgeLogs.value.take(20)

            } finally {
                _isProcessingAi.value = false
            }
        }
    }

    // Rename Document & Move to Account Folder in documents/<Account>/
    fun renameAndFileDocument(docId: String, newFileName: String, newAccountPath: String) {
        viewModelScope.launch(Dispatchers.Default) {
            _documents.value = _documents.value.map { doc ->
                if (doc.id == docId) {
                    val updatedTxns = doc.transactions.map { tx ->
                        tx.copy(knownAccount = newAccountPath)
                    }
                    doc.copy(
                        fileName = newFileName,
                        accountPath = newAccountPath,
                        isRenamed = true,
                        transactions = updatedTxns
                    )
                } else {
                    doc
                }
            }

            if (_activeViewingDocument.value?.id == docId) {
                _activeViewingDocument.value = _documents.value.firstOrNull { it.id == docId }
            }
        }
    }

    // Find Candidates for a specific StatementTransaction
    fun getCandidatesForTransaction(txn: StatementTransaction): List<MergeCandidate> {
        val pending = PendingTransaction(
            id = txn.id,
            date = txn.date,
            payee = txn.payee,
            narration = txn.narration,
            knownPosting = BeancountPosting(
                account = txn.knownAccount,
                number = -txn.amount,
                currency = txn.currency
            ),
            predictedPosting = BeancountPosting(
                account = txn.predictedAccount,
                number = txn.amount,
                currency = txn.currency
            ),
            rawSourceText = "${txn.payee} ${txn.narration}",
            pageNum = txn.pageNum,
            bbox = txn.bbox
        )
        val existingTxns = _parsedLedger.value?.transactions ?: emptyList()
        return reconciler.findCandidates(pending, existingTxns)
    }

    // Reconcile a specific Statement Transaction from BBox Click
    fun reconcileDocumentTransaction(docId: String, txnId: String, candidate: MergeCandidate) {
        viewModelScope.launch(Dispatchers.Default) {
            val mergedString = candidate.proposedMergedString.ifEmpty {
                BeancountFormatter.formatTransaction(candidate.proposedMergedTransaction)
            }

            val existingTx = candidate.existingTransaction
            val updatedText = if (existingTx != null) {
                val rawTarget = existingTx.rawText.trim()
                if (rawTarget.isNotBlank() && _rawText.value.contains(rawTarget)) {
                    _rawText.value.replace(rawTarget, mergedString.trim())
                } else {
                    val headerNeedle = "${existingTx.date} ${existingTx.flag}"
                    val idx = _rawText.value.indexOf(headerNeedle)
                    if (idx >= 0) {
                        val endIdx = _rawText.value.indexOf("\n\n", idx).let { if (it == -1) _rawText.value.length else it }
                        _rawText.value.replaceRange(idx, endIdx, mergedString.trim())
                    } else {
                        _rawText.value + "\n\n" + mergedString.trim()
                    }
                }
            } else {
                _rawText.value + "\n\n" + mergedString.trim()
            }

            _rawText.value = updatedText
            reparseLedger(updatedText, "Reconciled Txn $txnId with Candidate")

            // Update document's transaction status
            _documents.value = _documents.value.map { d ->
                if (d.id == docId) {
                    val updatedList = d.transactions.map { tx ->
                        if (tx.id == txnId) {
                            tx.copy(isReconciled = true, isFixme = false)
                        } else tx
                    }
                    d.copy(transactions = updatedList)
                } else d
            }

            if (_activeViewingDocument.value?.id == docId) {
                _activeViewingDocument.value = _documents.value.firstOrNull { it.id == docId }
            }
        }
    }

    // Mark Transaction as FIXME or Assign Account
    fun markTransactionFixmeOrAccount(docId: String, txnId: String, targetAccount: String, keepAsFixme: Boolean) {
        viewModelScope.launch(Dispatchers.Default) {
            val doc = _documents.value.firstOrNull { it.id == docId }
            val stmtTxn = doc?.transactions?.firstOrNull { it.id == txnId }

            if (stmtTxn != null) {
                val counterAccount = if (keepAsFixme) "Expenses:FIXME" else targetAccount
                val pending = PendingTransaction(
                    id = stmtTxn.id,
                    date = stmtTxn.date,
                    payee = stmtTxn.payee,
                    narration = stmtTxn.narration,
                    knownPosting = BeancountPosting(
                        account = stmtTxn.knownAccount,
                        number = -stmtTxn.amount,
                        currency = stmtTxn.currency
                    ),
                    predictedPosting = BeancountPosting(
                        account = counterAccount,
                        number = stmtTxn.amount,
                        currency = stmtTxn.currency
                    ),
                    rawSourceText = "${stmtTxn.payee} ${stmtTxn.narration}".trim().ifEmpty { stmtTxn.payee },
                    pageNum = stmtTxn.pageNum,
                    bbox = stmtTxn.bbox
                )
                // When adding a new or FIXME directive from a document statement, only the known/source account posting (e.g. Assets:BofA:Checking)
                // receives the confirmation metadata (date and source_desc). Counter accounts (like Expenses:Groceries or Expenses:FIXME)
                // must NOT have metadata attached.
                val newTx = reconciler.buildNewTransaction(pending, counterAccount)
                val newTxStr = BeancountFormatter.formatTransaction(newTx)
                val updatedText = _rawText.value + "\n\n" + newTxStr.trim()
                _rawText.value = updatedText
                reparseLedger(updatedText, "Added ${if (keepAsFixme) "FIXME" else "Assigned"} Directive for $txnId")
            }

            _documents.value = _documents.value.map { d ->
                if (d.id == docId) {
                    val updatedList = d.transactions.map { tx ->
                        if (tx.id == txnId) {
                            tx.copy(
                                predictedAccount = if (keepAsFixme) "Expenses:FIXME" else targetAccount,
                                isFixme = keepAsFixme,
                                isReconciled = !keepAsFixme
                            )
                        } else tx
                    }
                    d.copy(transactions = updatedList)
                } else d
            }

            if (_activeViewingDocument.value?.id == docId) {
                _activeViewingDocument.value = _documents.value.firstOrNull { it.id == docId }
            }
        }
    }

    fun ingestFinancialText(rawSmsText: String) {
        viewModelScope.launch(Dispatchers.Default) {
            _isProcessingAi.value = true
            val startTime = System.currentTimeMillis()
            try {
                val currentAccounts = _parsedLedger.value?.accounts?.map { it.name } ?: listOf(
                    "Assets:Bank:Checking",
                    "Expenses:Food:Groceries",
                    "Expenses:Food:Restaurants",
                    "Liabilities:CreditCard:HDFC"
                )

                val extractedPayload = ingestionService.parseDocumentOrText(
                    rawInputText = rawSmsText,
                    activeAccounts = currentAccounts,
                    baseUrl = _apiBaseUrl.value,
                    apiKey = _apiKey.value,
                    modelName = _selectedModel.value
                )

                val pending = PendingTransaction(
                    id = UUID.randomUUID().toString(),
                    date = extractedPayload.date,
                    payee = extractedPayload.payee,
                    narration = extractedPayload.narration,
                    knownPosting = BeancountPosting(
                        account = extractedPayload.knownAccount,
                        number = -extractedPayload.amount,
                        currency = extractedPayload.currency
                    ),
                    predictedPosting = BeancountPosting(
                        account = extractedPayload.predictedAccount,
                        number = extractedPayload.amount,
                        currency = extractedPayload.currency
                    ),
                    rawSourceText = rawSmsText
                )

                _pendingTransaction.value = pending

                val existingTxns = _parsedLedger.value?.transactions ?: emptyList()
                val candidates = reconciler.findCandidates(pending, existingTxns)
                _reconciliationCandidates.value = candidates

                val elapsed = System.currentTimeMillis() - startTime
                val topCandidate = candidates.firstOrNull { it.isRecommended } ?: candidates.firstOrNull()
                val reconLog = BridgeExecutionLog(
                    id = UUID.randomUUID().toString(),
                    timestamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()),
                    action = "beancount.reconcile.find_candidates()",
                    requestPayload = "Pending: ${pending.payee} (${pending.knownPosting.number} ${pending.knownPosting.currency})",
                    responsePayload = "Generated ${candidates.size} candidates. Best match: ${(topCandidate?.score ?: 0.0) * 100}% confidence",
                    latencyMs = elapsed,
                    status = "NATIVE KOTLIN SUCCESS (${candidates.size} Candidates)",
                    memoryUsageMb = 0.85
                )

                _bridgeLogs.value = listOf(reconLog) + _bridgeLogs.value.take(20)

            } finally {
                _isProcessingAi.value = false
            }
        }
    }

    fun applyCandidate(candidate: MergeCandidate) {
        viewModelScope.launch(Dispatchers.Default) {
            val txn = candidate.proposedMergedTransaction
            val newDirective = """

${txn.date} ${txn.flag} "${txn.payee}" "${txn.narration}"
${txn.postings.joinToString("\n") { "  ${it.account}               ${String.format("%.2f", it.number ?: 0.0)} ${it.currency}" }}
""".trimIndent()

            val updatedText = _rawText.value + newDirective
            _rawText.value = updatedText
            reparseLedger(updatedText, "Accepted Candidate (${candidate.candidateType})")

            dismissReconciliationSheet()
        }
    }

    fun dismissReconciliationSheet() {
        _pendingTransaction.value = null
        _reconciliationCandidates.value = emptyList()
    }

    fun clearLogs() {
        _bridgeLogs.value = emptyList()
    }
}

