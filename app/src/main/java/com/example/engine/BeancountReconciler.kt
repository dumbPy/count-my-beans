package com.example.engine

import com.example.data.model.BeancountPosting
import com.example.data.model.BeancountTransaction
import com.example.data.model.MergeCandidate
import com.example.data.model.PendingTransaction
import com.example.data.model.PostingMetadata
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class BeancountReconciler(
    private val dateToleranceDays: Long = 5,
    private val scoreThreshold: Double = 0.35
) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /**
     * Finds candidate matches for an incoming pending transaction against existing ledger transactions
     * following the beancount-import matching specification.
     * Only unconfirmed postings from the ledger (postings without source_desc or confirmed metadata)
     * are considered for matching.
     * Matches are filtered by date tolerance (+- 5 days) and amount match (+- 0.1 units) with matching currency and sign.
     */
    fun findCandidates(
        pending: PendingTransaction,
        existingTransactions: List<BeancountTransaction>
    ): List<MergeCandidate> {
        val candidates = mutableListOf<MergeCandidate>()
        val pendingAmt = pending.knownPosting.number ?: return emptyList()
        val pendingCurrency = pending.knownPosting.currency

        for (tx in existingTransactions) {
            // Find unconfirmed postings on this transaction that match the pending posting
            // An unconfirmed posting has no source_desc in its metadata.
            val matchingUnconfirmedPosting = tx.postings.firstOrNull { posting ->
                val hasSourceDesc = posting.metadata?.sourceDesc?.isNotBlank() == true
                if (hasSourceDesc) {
                    false
                } else {
                    // Must be the same account as pending (the statement account), OR a placeholder (FIXME/Unassigned), OR an asset/liability account for transfer
                    val isPlaceholder = posting.account.contains("FIXME", ignoreCase = true) ||
                            posting.account.contains("Unassigned", ignoreCase = true) ||
                            posting.account.contains("Pending", ignoreCase = true)
                    val isSameAccount = posting.account.equals(pending.knownPosting.account, ignoreCase = true)
                    val isAssetOrLiab = posting.account.startsWith("Assets:", ignoreCase = true) || posting.account.startsWith("Liabilities:", ignoreCase = true)

                    val isEligibleAccount = isSameAccount || isPlaceholder || isAssetOrLiab
                    if (!isEligibleAccount) return@firstOrNull false

                    val postingAmt = posting.number ?: 0.0
                    val currencyMatch = posting.currency.equals(pendingCurrency, ignoreCase = true) || posting.currency.isBlank()
                    // Check if posting amount matches (+- 0.1) either inverted or same sign
                    val amountMatch = abs(abs(postingAmt) - abs(pendingAmt)) <= 0.101
                    val signMatch = (postingAmt * pendingAmt) > 0 || abs(postingAmt - pendingAmt) <= 0.101 || abs(postingAmt + pendingAmt) <= 0.101
                    currencyMatch && amountMatch && signMatch
                }
            }

            if (matchingUnconfirmedPosting == null) continue

            // Date difference check (+- dateToleranceDays tolerance, default 5 days matching beancount-import)
            val daysDiff = calculateDaysDifference(pending.date, tx.date)
            if (daysDiff > dateToleranceDays) continue

            val score = calculateMatchScore(pending, tx, matchingUnconfirmedPosting, daysDiff)
            val proposedMerged = buildMergedTransaction(pending, tx)
            val originalStr = BeancountFormatter.formatTransaction(tx)
            val mergedStr = BeancountFormatter.formatTransaction(proposedMerged)
            val diffLines = BeancountFormatter.computeDiff(originalStr, mergedStr)

            val type = if (isExactDuplicate(pending, tx)) {
                MergeCandidate.CandidateType.DUPLICATE_IMPORT
            } else {
                MergeCandidate.CandidateType.EXACT_MERGE
            }

            val confidencePct = (score * 100).toInt().coerceIn(1, 100)
            candidates.add(
                MergeCandidate(
                    id = UUID.randomUUID().toString(),
                    score = score,
                    candidateType = type,
                    existingTransaction = tx,
                    proposedMergedTransaction = proposedMerged,
                    proposedMergedString = mergedStr,
                    explanation = "Merge with unconfirmed posting in ${tx.payee.ifEmpty { tx.narration }} on ${tx.date} ($confidencePct% match)",
                    isRecommended = false,
                    diffLines = diffLines
                )
            )
        }

        // Sort candidates descending by match score
        candidates.sortByDescending { it.score }

        // Mark highest candidate as recommended if score >= 0.50
        return candidates.mapIndexed { index, candidate ->
            if (index == 0 && candidate.score >= 0.50) {
                candidate.copy(isRecommended = true)
            } else {
                candidate
            }
        }
    }

    private fun calculateMatchScore(
        pending: PendingTransaction,
        candidate: BeancountTransaction,
        targetPosting: BeancountPosting,
        daysDiff: Long
    ): Double {
        // 1. Date Decay (0 to 3 days)
        val dateScore = exp(-daysDiff.toDouble() / 2.0)

        // 2. Unconfirmed / FIXME Bonus
        val isFixme = targetPosting.account.contains("FIXME", ignoreCase = true) ||
                targetPosting.account.contains("Pending", ignoreCase = true) ||
                targetPosting.account.contains("Unassigned", ignoreCase = true)
        val accountScore = if (isFixme) 1.0 else 0.8

        // 3. Text & Payee Similarity (Jaro-Winkler)
        val pendingText = "${pending.payee} ${pending.narration}".trim()
        val candidateText = "${candidate.payee} ${candidate.narration}".trim()
        val textScore = if (pendingText.isNotBlank() && candidateText.isNotBlank()) {
            jaroWinklerDistance(pendingText, candidateText)
        } else {
            0.5
        }

        // Weighted Scoring Matrix
        return (0.45 * 1.0) + (0.30 * dateScore) + (0.15 * accountScore) + (0.10 * textScore)
    }

    fun buildMergedTransaction(pending: PendingTransaction, existing: BeancountTransaction): BeancountTransaction {
        val mergedPostings = mutableListOf<BeancountPosting>()
        var knownPostingMatched = false
        val pendingAmt = pending.knownPosting.number ?: 0.0

        val sourceDesc = pending.rawSourceText.ifEmpty { pending.payee }

        // Find the most appropriate posting in existing to attach this confirmed import info
        // First check exact account match for the statement account, otherwise find an unconfirmed placeholder or asset/liab posting with matching amount
        val targetPostingIndex = existing.postings.indexOfFirst { p ->
            p.account.equals(pending.knownPosting.account, ignoreCase = true) && p.metadata?.sourceDesc.isNullOrBlank()
        }.let { idx ->
            if (idx >= 0) idx else existing.postings.indexOfFirst { p ->
                val isPlaceholder = p.account.contains("FIXME", ignoreCase = true) ||
                        p.account.contains("Unassigned", ignoreCase = true) ||
                        p.account.contains("Pending", ignoreCase = true)
                val isAssetOrLiab = p.account.startsWith("Assets:", ignoreCase = true) || p.account.startsWith("Liabilities:", ignoreCase = true)
                val pAmt = p.number ?: 0.0
                (isPlaceholder || isAssetOrLiab) && p.metadata?.sourceDesc.isNullOrBlank() && abs(abs(pAmt) - abs(pendingAmt)) <= 0.101
            }
        }

        for ((idx, p) in existing.postings.withIndex()) {
            if (idx == targetPostingIndex) {
                knownPostingMatched = true
                val newMeta = (p.metadata ?: PostingMetadata()).copy(
                    duplicateSource = pending.date,
                    sourceDesc = sourceDesc
                )
                // If the account was a placeholder (like FIXME or Unassigned), replace it with known or predicted account
                val newAccount = if (p.account.contains("FIXME", ignoreCase = true) || p.account.contains("Unassigned", ignoreCase = true)) {
                    if (pending.knownPosting.account.isNotBlank() && !pending.knownPosting.account.contains("FIXME", ignoreCase = true)) {
                        pending.knownPosting.account
                    } else {
                        p.account
                    }
                } else {
                    p.account
                }
                mergedPostings.add(p.copy(account = newAccount, metadata = newMeta))
            } else if (p.account.contains("FIXME", ignoreCase = true) &&
                pending.predictedPosting.account.isNotBlank() &&
                !pending.predictedPosting.account.contains("FIXME", ignoreCase = true)
            ) {
                mergedPostings.add(p.copy(account = pending.predictedPosting.account))
            } else {
                mergedPostings.add(p)
            }
        }

        if (!knownPostingMatched) {
            val meta = PostingMetadata(duplicateSource = pending.date, sourceDesc = sourceDesc)
            mergedPostings.add(pending.knownPosting.copy(metadata = meta))
        }

        val payeeStr = existing.payee.ifEmpty { pending.payee }
        val narrationStr = existing.narration.ifEmpty { pending.narration }

        return BeancountTransaction(
            id = UUID.randomUUID().toString(),
            date = existing.date,
            flag = existing.flag,
            payee = payeeStr,
            narration = narrationStr,
            postings = mergedPostings,
            tags = existing.tags,
            rawText = ""
        )
    }

    fun buildNewTransaction(pending: PendingTransaction, counterAccount: String = "Expenses:FIXME"): BeancountTransaction {
        val knownNum = pending.knownPosting.number ?: 0.0
        val sourceDesc = pending.rawSourceText.ifEmpty { pending.payee }
        val meta = PostingMetadata(duplicateSource = pending.date, sourceDesc = sourceDesc)

        val knownPosting = pending.knownPosting.copy(metadata = meta)
        val counterPosting = BeancountPosting(
            account = counterAccount,
            number = -knownNum,
            currency = pending.knownPosting.currency
        )

        return BeancountTransaction(
            id = UUID.randomUUID().toString(),
            date = pending.date,
            flag = if (counterAccount.contains("FIXME")) "!" else "*",
            payee = pending.payee,
            narration = pending.narration,
            postings = listOf(knownPosting, counterPosting),
            tags = emptyList(),
            rawText = ""
        )
    }

    private fun isExactDuplicate(pending: PendingTransaction, candidate: BeancountTransaction): Boolean {
        if (pending.date == candidate.date && pending.payee.equals(candidate.payee, ignoreCase = true)) {
            val pendingAmt = pending.knownPosting.number ?: return false
            return candidate.postings.any { p ->
                p.number?.let { abs(it - pendingAmt) < 0.01 } ?: false
            }
        }
        return false
    }

    private fun calculateDaysDifference(dateStr1: String, dateStr2: String): Long {
        return try {
            val d1 = dateFormat.parse(dateStr1)
            val d2 = dateFormat.parse(dateStr2)
            if (d1 != null && d2 != null) {
                abs(d1.time - d2.time) / (1000 * 60 * 60 * 24)
            } else 0L
        } catch (e: Exception) {
            0L
        }
    }

    fun jaroWinklerDistance(s1: String, s2: String): Double {
        val jaro = jaroDistance(s1.lowercase(), s2.lowercase())
        if (jaro < 0.7) return jaro

        var prefix = 0
        val maxPrefix = min(4, min(s1.length, s2.length))
        for (i in 0 until maxPrefix) {
            if (s1[i].lowercaseChar() == s2[i].lowercaseChar()) {
                prefix++
            } else {
                break
            }
        }

        return jaro + prefix * 0.1 * (1.0 - jaro)
    }

    private fun jaroDistance(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        val len1 = s1.length
        val len2 = s2.length
        if (len1 == 0 || len2 == 0) return 0.0

        val matchDistance = max(len1, len2) / 2 - 1
        if (matchDistance < 0) return 0.0

        val s1Matches = BooleanArray(len1)
        val s2Matches = BooleanArray(len2)

        var matches = 0
        var transpositions = 0

        for (i in 0 until len1) {
            val start = max(0, i - matchDistance)
            val end = min(i + matchDistance + 1, len2)

            for (j in start until end) {
                if (s2Matches[j]) continue
                if (s1[i] != s2[j]) continue
                s1Matches[i] = true
                s2Matches[j] = true
                matches++
                break
            }
        }

        if (matches == 0) return 0.0

        var k = 0
        for (i in 0 until len1) {
            if (!s1Matches[i]) continue
            while (!s2Matches[k]) k++
            if (s1[i] != s2[k]) transpositions++
            k++
        }

        val m = matches.toDouble()
        return (m / len1 + m / len2 + (m - transpositions / 2.0) / m) / 3.0
    }
}
