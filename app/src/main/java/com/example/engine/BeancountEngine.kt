package com.example.engine

import com.example.data.model.BeancountAccount
import com.example.data.model.BeancountLedger
import com.example.data.model.BeancountPosting
import com.example.data.model.BeancountTransaction
import com.example.data.model.BoundingBox
import com.example.data.model.PostingMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object BeancountEngine {

    fun parseLedger(name: String, content: String): BeancountLedger {
        val startTime = System.currentTimeMillis()
        val lines = content.split("\n")

        val accountMap = mutableMapOf<String, BeancountAccount>()
        val transactions = mutableListOf<BeancountTransaction>()
        val parseErrors = mutableListOf<String>()

        var currentTxnDate: String? = null
        var currentFlag = "*"
        var currentPayee = ""
        var currentNarration = ""
        var currentPostings = mutableListOf<BeancountPosting>()
        var currentRawLines = mutableListOf<String>()

        fun finalizeTransaction() {
            if (currentTxnDate != null && currentPostings.isNotEmpty()) {
                // Auto-calculate missing posting amount if needed
                val balancedPostings = balancePostings(currentPostings)
                
                // Track accounts from postings
                for (posting in balancedPostings) {
                    if (!accountMap.containsKey(posting.account)) {
                        accountMap[posting.account] = BeancountAccount(
                            name = posting.account,
                            type = classifyAccount(posting.account),
                            openDate = currentTxnDate ?: "2026-01-01"
                        )
                    }
                }

                transactions.add(
                    BeancountTransaction(
                        id = UUID.randomUUID().toString(),
                        date = currentTxnDate!!,
                        flag = currentFlag,
                        payee = currentPayee,
                        narration = currentNarration,
                        postings = balancedPostings,
                        rawText = currentRawLines.joinToString("\n")
                    )
                )
            }
            currentTxnDate = null
            currentFlag = "*"
            currentPayee = ""
            currentNarration = ""
            currentPostings = mutableListOf()
            currentRawLines = mutableListOf()
        }

        for ((index, rawLine) in lines.withIndex()) {
            val lineNum = index + 1
            val trimmed = rawLine.trim()

            // Skip empty lines or comments
            if (trimmed.isEmpty() || trimmed.startsWith(";") || trimmed.startsWith("#") || trimmed.startsWith("option")) {
                if (currentTxnDate != null && trimmed.isEmpty()) {
                    finalizeTransaction()
                }
                continue
            }

            val tokens = trimmed.split("\\s+".toRegex())

            // Check for Account Open directive: YYYY-MM-DD open Account:Name USD
            if (tokens.size >= 3 && tokens[1] == "open") {
                finalizeTransaction()
                val date = tokens[0]
                val accName = tokens[2]
                val currency = if (tokens.size >= 4) tokens[3] else "USD"
                accountMap[accName] = BeancountAccount(
                    name = accName,
                    type = classifyAccount(accName),
                    openDate = date,
                    currency = currency
                )
                continue
            }

            // Check for Transaction header: YYYY-MM-DD * "Payee" "Narration"
            if (tokens.isNotEmpty() && isDateString(tokens[0])) {
                finalizeTransaction()
                currentTxnDate = tokens[0]
                currentRawLines.add(rawLine)

                val restOfHeader = trimmed.substring(tokens[0].length).trim()
                if (restOfHeader.isNotEmpty()) {
                    currentFlag = when {
                        restOfHeader.startsWith("*") -> "*"
                        restOfHeader.startsWith("!") -> "!"
                        else -> "*"
                    }
                    val restWithoutFlag = if (restOfHeader.startsWith("*") || restOfHeader.startsWith("!")) {
                        restOfHeader.substring(1).trim()
                    } else {
                        restOfHeader
                    }

                    // Extract quotes
                    val quotes = extractQuotes(restWithoutFlag)
                    when (quotes.size) {
                        0 -> {
                            currentNarration = restWithoutFlag
                        }
                        1 -> {
                            currentNarration = quotes[0]
                        }
                        else -> {
                            currentPayee = quotes[0]
                            currentNarration = quotes[1]
                        }
                    }
                }
                continue
            }

            // Check for metadata line or posting line under transaction
            if (currentTxnDate != null && (rawLine.startsWith(" ") || rawLine.startsWith("\t"))) {
                currentRawLines.add(rawLine)

                val isPosting = trimmed.startsWith("Assets:") ||
                        trimmed.startsWith("Liabilities:") ||
                        trimmed.startsWith("Equity:") ||
                        trimmed.startsWith("Expenses:") ||
                        trimmed.startsWith("Income:") ||
                        trimmed.matches("^[A-Z][A-Za-z0-9-_]*:.*".toRegex())

                // Check if this line is a metadata key-value (e.g., date: ..., source_desc: "...", document: "...", page_num: 2, bbox: [340, 120, 360, 480])
                if (!isPosting && currentPostings.isNotEmpty() && trimmed.contains(":")) {
                    val metaParts = trimmed.split(":", limit = 2)
                    val key = metaParts[0].trim()
                    val valueRaw = metaParts[1].trim()
                    val value = valueRaw.removePrefix("\"").removeSuffix("\"")

                    val lastPosting = currentPostings.last()
                    val existingMeta = lastPosting.metadata ?: PostingMetadata()

                    val updatedMeta = when (key.lowercase()) {
                        "date" -> existingMeta.copy(duplicateSource = valueRaw)
                        "source_desc" -> existingMeta.copy(sourceDesc = value)
                        "document" -> existingMeta.copy(document = value)
                        "page_num" -> existingMeta.copy(pageNum = value.toIntOrNull())
                        "bbox" -> {
                            val bboxList = parseBboxList(valueRaw)
                            if (bboxList.size == 4) {
                                existingMeta.copy(bbox = BoundingBox(bboxList[0], bboxList[1], bboxList[2], bboxList[3]))
                            } else existingMeta
                        }
                        "duplicate_source" -> existingMeta.copy(duplicateSource = valueRaw)
                        else -> existingMeta
                    }

                    currentPostings[currentPostings.lastIndex] = lastPosting.copy(metadata = updatedMeta)
                    continue
                }

                val postingTokens = trimmed.split("\\s+".toRegex())
                if (postingTokens.isNotEmpty() && !trimmed.startsWith(";")) {
                    val accName = postingTokens[0]
                    var numVal: Double? = null
                    var currency = "USD"

                    if (postingTokens.size >= 2) {
                        numVal = postingTokens[1].toDoubleOrNull()
                    }
                    if (postingTokens.size >= 3) {
                        currency = postingTokens[2]
                    }

                    currentPostings.add(
                        BeancountPosting(
                            account = accName,
                            number = numVal,
                            currency = currency,
                            rawString = trimmed
                        )
                    )
                }
                continue
            }
        }

        finalizeTransaction()

        // Calculate Account Balances
        val calculatedAccounts = accountMap.values.map { account ->
            var sum = 0.0
            for (txn in transactions) {
                for (p in txn.postings) {
                    if (p.account == account.name && p.number != null) {
                        sum += p.number
                    }
                }
            }
            account.copy(balance = sum)
        }.sortedBy { it.name }

        val elapsed = System.currentTimeMillis() - startTime

        return BeancountLedger(
            name = name,
            rawContent = content,
            accounts = calculatedAccounts,
            transactions = transactions,
            parseErrors = parseErrors,
            parseTimeMs = elapsed
        )
    }

    private fun balancePostings(postings: List<BeancountPosting>): List<BeancountPosting> {
        val filledCount = postings.count { it.number != null }
        if (filledCount == postings.size) return postings

        // If exactly 1 posting omits amount, calculate residual balance
        if (filledCount == postings.size - 1) {
            val sumFilled = postings.mapNotNull { it.number }.sum()
            val residual = -sumFilled
            return postings.map { posting ->
                if (posting.number == null) {
                    posting.copy(number = residual)
                } else {
                    posting
                }
            }
        }
        return postings
    }

    private fun classifyAccount(name: String): BeancountAccount.AccountType {
        val lower = name.lowercase()
        return when {
            lower.startsWith("assets") -> BeancountAccount.AccountType.ASSETS
            lower.startsWith("liabilities") -> BeancountAccount.AccountType.LIABILITIES
            lower.startsWith("equity") -> BeancountAccount.AccountType.EQUITY
            lower.startsWith("expenses") -> BeancountAccount.AccountType.EXPENSES
            lower.startsWith("income") -> BeancountAccount.AccountType.INCOME
            else -> BeancountAccount.AccountType.OTHER
        }
    }

    private fun isDateString(str: String): Boolean {
        val parts = str.split("-")
        return parts.size == 3 && parts[0].length == 4 && parts[1].length == 2 && parts[2].length == 2
    }

    private fun parseBboxList(raw: String): List<Int> {
        return try {
            val cleaned = raw.replace("[", "").replace("]", "").trim()
            cleaned.split(",").map { it.trim().toInt() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun extractQuotes(text: String): List<String> {
        val results = mutableListOf<String>()
        var inQuote = false
        var sb = StringBuilder()
        for (ch in text) {
            if (ch == '"') {
                if (inQuote) {
                    results.add(sb.toString())
                    sb = StringBuilder()
                    inQuote = false
                } else {
                    inQuote = true
                }
            } else if (inQuote) {
                sb.append(ch)
            }
        }
        return results
    }

    // JSON Serializer for Python Bridge simulation protocol
    fun serializeLedgerToJson(ledger: BeancountLedger): String {
        val root = JSONObject()
        root.put("status", "success")
        root.put("ledger_name", ledger.name)
        root.put("engine", ledger.engineName)
        root.put("parse_time_ms", ledger.parseTimeMs)
        root.put("transaction_count", ledger.transactions.size)
        root.put("account_count", ledger.accounts.size)

        val accountsArr = JSONArray()
        for (acc in ledger.accounts) {
            val accObj = JSONObject()
            accObj.put("name", acc.name)
            accObj.put("type", acc.type.name)
            accObj.put("balance", acc.balance)
            accObj.put("currency", acc.currency)
            accountsArr.put(accObj)
        }
        root.put("accounts", accountsArr)

        val txArr = JSONArray()
        for (tx in ledger.transactions) {
            val txObj = JSONObject()
            txObj.put("id", tx.id)
            txObj.put("date", tx.date)
            txObj.put("flag", tx.flag)
            txObj.put("payee", tx.payee)
            txObj.put("narration", tx.narration)

            val postingsArr = JSONArray()
            for (p in tx.postings) {
                val pObj = JSONObject()
                pObj.put("account", p.account)
                pObj.put("number", p.number ?: 0.0)
                pObj.put("currency", p.currency)
                postingsArr.put(pObj)
            }
            txObj.put("postings", postingsArr)
            txArr.put(txObj)
        }
        root.put("transactions", txArr)

        return root.toString(2)
    }

    fun formatNewDirective(
        date: String,
        payee: String,
        narration: String,
        expenseAccount: String,
        assetOrLiabilityAccount: String,
        amount: Double,
        currency: String = "USD"
    ): String {
        val amountStr = String.format("%.2f", amount)
        val negAmountStr = String.format("%.2f", -amount)

        return """

$date * "$payee" "$narration"
  $expenseAccount               $amountStr $currency
  $assetOrLiabilityAccount            $negAmountStr $currency
""".trimIndent()
    }
}
