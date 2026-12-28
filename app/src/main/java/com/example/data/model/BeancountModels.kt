package com.example.data.model

data class BoundingBox(
    val ymin: Int,
    val xmin: Int,
    val ymax: Int,
    val xmax: Int
) {
    fun toNormalizedArray(): List<Int> = listOf(ymin, xmin, ymax, xmax)
}

data class PostingMetadata(
    val sourceDesc: String? = null,
    val document: String? = null,
    val pageNum: Int? = null,
    val bbox: BoundingBox? = null,
    val duplicateSource: String? = null
)

data class BeancountPosting(
    val account: String,
    val number: Double? = null,
    val currency: String = "USD",
    val rawString: String = "",
    val metadata: PostingMetadata? = null
)

data class BeancountTransaction(
    val id: String,
    val date: String,
    val flag: String = "*",
    val payee: String = "",
    val narration: String = "",
    val postings: List<BeancountPosting> = emptyList(),
    val tags: List<String> = emptyList(),
    val rawText: String = "",
    val isUnconfirmed: Boolean = postings.any { it.account.contains("FIXME", ignoreCase = true) }
)

data class BeancountAccount(
    val name: String,
    val type: AccountType,
    val openDate: String = "",
    val currency: String = "USD",
    val balance: Double = 0.0
) {
    enum class AccountType {
        ASSETS, LIABILITIES, EQUITY, EXPENSES, INCOME, OTHER
    }
}

data class BeancountLedger(
    val name: String,
    val rawContent: String,
    val accounts: List<BeancountAccount>,
    val transactions: List<BeancountTransaction>,
    val parseErrors: List<String> = emptyList(),
    val parseTimeMs: Long = 0L,
    val engineName: String = "Kotlin Local Ledger Engine"
)

data class BridgeExecutionLog(
    val id: String,
    val timestamp: String,
    val action: String,
    val requestPayload: String,
    val responsePayload: String,
    val latencyMs: Long,
    val status: String,
    val memoryUsageMb: Double
)

data class PendingTransaction(
    val id: String,
    val date: String,
    val payee: String,
    val narration: String,
    val knownPosting: BeancountPosting,
    val predictedPosting: BeancountPosting,
    val rawSourceText: String,
    val documentName: String = "2026-06-01.accountA_may_statement.pdf",
    val pageNum: Int = 2,
    val bbox: BoundingBox = BoundingBox(340, 120, 360, 480)
)

data class CandidateDiffLine(
    val text: String,
    val isAdded: Boolean = false,
    val isRemoved: Boolean = false,
    val isHeader: Boolean = false
)

data class MergeCandidate(
    val id: String,
    val score: Double,
    val candidateType: CandidateType,
    val existingTransaction: BeancountTransaction?,
    val proposedMergedTransaction: BeancountTransaction,
    val proposedMergedString: String = "",
    val explanation: String,
    val isRecommended: Boolean = false,
    val diffLines: List<CandidateDiffLine> = emptyList(),
    val targetCounterAccount: String = "Expenses:FIXME"
) {
    enum class CandidateType {
        EXACT_MERGE,
        DUPLICATE_IMPORT,
        NEW_TRANSACTION
    }
}

data class ExtractedAiPayload(
    val date: String,
    val amount: Double,
    val currency: String,
    val knownAccount: String,
    val predictedAccount: String,
    val payee: String,
    val narration: String,
    val confidence: Double = 0.92,
    val pageNum: Int = 1,
    val bbox: BoundingBox = BoundingBox(200, 100, 240, 500)
)

data class StatementTransaction(
    val id: String,
    val date: String,
    val payee: String,
    val narration: String,
    val amount: Double,
    val currency: String = "USD",
    val knownAccount: String,
    val predictedAccount: String,
    val pageNum: Int = 1,
    val bbox: BoundingBox = BoundingBox(120, 80, 160, 420),
    val isReconciled: Boolean = false,
    val isFixme: Boolean = false,
    val candidates: List<MergeCandidate> = emptyList()
)

data class StatementDocument(
    val id: String,
    val originalFileName: String,
    val fileName: String,
    val predictedFileName: String,
    val accountPath: String,
    val predictedAccountPath: String,
    val date: String,
    val totalPages: Int,
    val isUnlocked: Boolean = true,
    val isRenamed: Boolean = false,
    val transactions: List<StatementTransaction> = emptyList()
) {
    val extractedCount: Int get() = transactions.size
    val unreconciledCount: Int get() = transactions.count { !it.isReconciled && !it.isFixme }
    val fixmeCount: Int get() = transactions.count { it.isFixme }
    val isPendingReconciliation: Boolean get() = !isRenamed || unreconciledCount > 0 || fixmeCount > 0
}

data class DocumentBBoxItem(
    val id: String,
    val transactionId: String,
    val pageNum: Int,
    val bbox: BoundingBox,
    val label: String,
    val amountStr: String,
    val linkedTransaction: BeancountTransaction
)

data class DashboardStats(
    val netWorth: Double,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val totalIncome: Double,
    val totalExpenses: Double,
    val unconfirmedCount: Int
)

data class PdfPassword(
    val id: String,
    val name: String,
    val passwordMasked: String,
    val isKeystoreSaved: Boolean = true
)

