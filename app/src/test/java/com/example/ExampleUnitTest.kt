package com.example

import com.example.data.model.BeancountPosting
import com.example.data.model.BeancountTransaction
import com.example.data.model.PendingTransaction
import com.example.data.sample.SampleLedgers
import com.example.engine.BeancountEngine
import com.example.engine.BeancountFormatter
import com.example.engine.BeancountReconciler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testParseSampleLedger() {
        val ledger = BeancountEngine.parseLedger("BofA", SampleLedgers.BOFA_CHECKING_LEDGER)
        assertEquals(7, ledger.accounts.size)
        assertEquals(4, ledger.transactions.size)
    }

    @Test
    fun testBeancountDiff() {
        val original = """
2026-01-12 * "Starbucks" "Morning coffee"
  Expenses:Coffee                   5.75 USD
  Assets:BofA:Checking             -5.75 USD
""".trim()

        val merged = """
2026-01-12 * "Starbucks" "Morning coffee"
  Expenses:Coffee                   5.75 USD
  Assets:BofA:Checking             -5.75 USD
    date: 2026-01-12
    source_desc: "STARBUCKS STORE #10423"
""".trim()

        val diff = BeancountFormatter.computeDiff(original, merged)
        assertTrue(diff.any { it.isAdded && it.text.contains("source_desc") })
    }

    @Test
    fun testFixmeReplacementDiff() {
        val original = """
2026-01-20 * "Target" "Household items"
  Expenses:FIXME                   84.50 USD
  Assets:BofA:Checking            -84.50 USD
""".trim()

        val merged = """
2026-01-20 * "Target" "Household items"
  Expenses:Groceries               84.50 USD
  Assets:BofA:Checking            -84.50 USD
    date: 2026-01-20
    source_desc: "TARGET STORE T-1284 POS Purchase San Jose CA"
""".trim()

        val diff = BeancountFormatter.computeDiff(original, merged)
        assertTrue(diff.any { it.isRemoved && it.text.contains("Expenses:FIXME") })
        assertTrue(diff.any { it.isAdded && it.text.contains("Expenses:Groceries") })
        assertTrue(diff.any { it.isAdded && it.text.contains("source_desc") })
    }

    @Test
    fun testReconcilerTargetFixmeMatch() {
        val ledger = BeancountEngine.parseLedger("BofA", SampleLedgers.BOFA_CHECKING_LEDGER)
        val pending = PendingTransaction(
            id = "test_target",
            date = "2026-01-20",
            payee = "TARGET STORE T-1284",
            narration = "POS Purchase San Jose CA",
            knownPosting = BeancountPosting("Assets:BofA:Checking", -84.50, "USD"),
            predictedPosting = BeancountPosting("Expenses:Groceries", 84.50, "USD"),
            rawSourceText = "TARGET STORE T-1284 POS Purchase San Jose CA"
        )
        val reconciler = BeancountReconciler()
        val candidates = reconciler.findCandidates(pending, ledger.transactions)
        val targetCandidate = candidates.firstOrNull { it.existingTransaction?.payee == "Target" }
        assertTrue(targetCandidate != null)
        assertTrue(targetCandidate!!.diffLines.any { it.isRemoved && it.text.contains("Expenses:FIXME") })
        assertTrue(targetCandidate.diffLines.any { it.isAdded && it.text.contains("Expenses:Groceries") })
    }

    @Test
    fun testTransferMatchingExcludesConfirmedPostings() {
        val ledgerText = """
2026-01-10 * "Transfer 1" "Account A to B"
  Assets:BankA                   -300.00 USD
    date: 2026-01-10
    source_desc: "BANK A TRANSFER OUT 1"
  Assets:BankB                    300.00 USD

2026-01-11 * "Transfer 2" "Account A to B"
  Assets:BankA                   -300.00 USD
    date: 2026-01-11
    source_desc: "BANK A TRANSFER OUT 2"
  Expenses:FIXME                  300.00 USD

2026-01-12 * "Transfer 3" "Account A to B"
  Assets:BankA                   -300.00 USD
    date: 2026-01-12
    source_desc: "BANK A TRANSFER OUT 3"
  Expenses:FIXME                  300.00 USD
""".trimIndent()

        val parsed = BeancountEngine.parseLedger("TestLedger", ledgerText)
        val reconciler = BeancountReconciler()

        // Incoming transfer on Bank B
        val incomingBankBTxn = PendingTransaction(
            id = "bank_b_incoming_1",
            date = "2026-01-11",
            payee = "BANK B INCOMING 300",
            narration = "Transfer from Bank A",
            knownPosting = BeancountPosting("Assets:BankB", 300.00, "USD"),
            predictedPosting = BeancountPosting("Assets:BankA", -300.00, "USD"),
            rawSourceText = "BANK B INCOMING 300"
        )

        val candidates = reconciler.findCandidates(incomingBankBTxn, parsed.transactions)
        // All 3 transactions have unconfirmed counter-postings (Transfer 1 has unconfirmed Assets:BankB, Transfer 2 has unconfirmed Expenses:FIXME, Transfer 3 has unconfirmed Expenses:FIXME)
        // Transfer 2 is on exact date 2026-01-11, so it should rank highest.
        assertEquals(3, candidates.size)
        assertEquals("Transfer 2", candidates[0].existingTransaction?.payee)

        // Now simulate confirming Transfer 2 by adding source_desc to its counter posting
        val confirmedLedgerText = """
2026-01-10 * "Transfer 1" "Account A to B"
  Assets:BankA                   -300.00 USD
    date: 2026-01-10
    source_desc: "BANK A TRANSFER OUT 1"
  Assets:BankB                    300.00 USD

2026-01-11 * "Transfer 2" "Account A to B"
  Assets:BankA                   -300.00 USD
    date: 2026-01-11
    source_desc: "BANK A TRANSFER OUT 2"
  Assets:BankB                    300.00 USD
    date: 2026-01-11
    source_desc: "BANK B INCOMING 300"

2026-01-12 * "Transfer 3" "Account A to B"
  Assets:BankA                   -300.00 USD
    date: 2026-01-12
    source_desc: "BANK A TRANSFER OUT 3"
  Expenses:FIXME                  300.00 USD
""".trimIndent()

        val confirmedParsed = BeancountEngine.parseLedger("TestLedger", confirmedLedgerText)
        val remainingCandidates = reconciler.findCandidates(incomingBankBTxn, confirmedParsed.transactions)
        // Transfer 2 is now completely confirmed (all its postings have source_desc), so only 2 candidates remain!
        assertEquals(2, remainingCandidates.size)
        assertTrue(remainingCandidates.none { it.existingTransaction?.payee == "Transfer 2" })
    }

    @Test
    fun testDateToleranceExcludesTransactionsBeyondFiveDays() {
        val ledgerText = """
2026-01-01 * "Early Store" "Old purchase"
  Expenses:FIXME                   50.00 USD
  Assets:BankA                    -50.00 USD

2026-01-08 * "Within Range Store" "Recent purchase"
  Expenses:FIXME                   50.00 USD
  Assets:BankA                    -50.00 USD
""".trimIndent()

        val parsed = BeancountEngine.parseLedger("TestLedger", ledgerText)
        val reconciler = BeancountReconciler(dateToleranceDays = 5)

        val pending = PendingTransaction(
            id = "pending_within_range",
            date = "2026-01-10", // 9 days from Jan 1 (excluded), 2 days from Jan 8 (included)
            payee = "STORE 101",
            narration = "Purchase",
            knownPosting = BeancountPosting("Assets:BankA", -50.00, "USD"),
            predictedPosting = BeancountPosting("Expenses:Groceries", 50.00, "USD"),
            rawSourceText = "STORE 101"
        )

        val candidates = reconciler.findCandidates(pending, parsed.transactions)
        assertEquals(1, candidates.size)
        assertEquals("Within Range Store", candidates[0].existingTransaction?.payee)
    }

    @Test
    fun testAmountMismatchExcluded() {
        val ledgerText = """
2026-01-10 * "Store A" "Different amount"
  Expenses:FIXME                   75.00 USD
  Assets:BankA                    -75.00 USD
""".trimIndent()

        val parsed = BeancountEngine.parseLedger("TestLedger", ledgerText)
        val reconciler = BeancountReconciler()

        val pending = PendingTransaction(
            id = "pending_diff_amt",
            date = "2026-01-10",
            payee = "Store A",
            narration = "Purchase",
            knownPosting = BeancountPosting("Assets:BankA", -50.00, "USD"),
            predictedPosting = BeancountPosting("Expenses:Groceries", 50.00, "USD"),
            rawSourceText = "Store A"
        )

        val candidates = reconciler.findCandidates(pending, parsed.transactions)
        assertEquals(0, candidates.size)
    }

    @Test
    fun testUnchangedPostingKeptWhiteAndMetadataAddedGreen() {
        val original = """
2026-01-12 * "Starbucks" "Morning coffee"
  Expenses:Coffee                   5.75 USD
  Assets:BofA:Checking             -5.75 USD
""".trim()

        val merged = """
2026-01-12 * "Starbucks" "Morning coffee"
  Expenses:Coffee                   5.75 USD
  Assets:BofA:Checking             -5.75 USD
    date: 2026-01-12
    source_desc: "STARBUCKS STORE #10423"
""".trim()

        val diff = BeancountFormatter.computeDiff(original, merged)
        // Expenses:Coffee and Assets:BofA:Checking should NOT be marked as removed or added
        val coffeeLine = diff.find { it.text.contains("Expenses:Coffee") }
        assertTrue(coffeeLine != null && !coffeeLine.isAdded && !coffeeLine.isRemoved)

        val checkingLine = diff.find { it.text.contains("Assets:BofA:Checking") }
        assertTrue(checkingLine != null && !checkingLine.isAdded && !checkingLine.isRemoved)

        // Metadata lines must be added (+)
        val dateMetaLine = diff.find { it.text.contains("date: 2026-01-12") }
        assertTrue(dateMetaLine != null && dateMetaLine.isAdded)

        val sourceMetaLine = diff.find { it.text.contains("source_desc:") }
        assertTrue(sourceMetaLine != null && sourceMetaLine.isAdded)
    }

    @Test
    fun testCandidateDateDecayRankingOrder() {
        val ledgerText = """
2026-01-08 * "Store" "4 days away"
  Expenses:FIXME                   100.00 USD
  Assets:BankA                    -100.00 USD

2026-01-12 * "Store" "Exact day"
  Expenses:FIXME                   100.00 USD
  Assets:BankA                    -100.00 USD

2026-01-10 * "Store" "2 days away"
  Expenses:FIXME                   100.00 USD
  Assets:BankA                    -100.00 USD
""".trimIndent()

        val parsed = BeancountEngine.parseLedger("TestLedger", ledgerText)
        val reconciler = BeancountReconciler(dateToleranceDays = 5)

        val pending = PendingTransaction(
            id = "pending_exact",
            date = "2026-01-12",
            payee = "Store",
            narration = "Purchase",
            knownPosting = BeancountPosting("Assets:BankA", -100.00, "USD"),
            predictedPosting = BeancountPosting("Expenses:General", 100.00, "USD"),
            rawSourceText = "Store"
        )

        val candidates = reconciler.findCandidates(pending, parsed.transactions)
        assertEquals(3, candidates.size)
        // Highest rank must be exact date (2026-01-12), followed by 2026-01-10, then 2026-01-08
        assertEquals("2026-01-12", candidates[0].existingTransaction?.date)
        assertEquals("2026-01-10", candidates[1].existingTransaction?.date)
        assertEquals("2026-01-08", candidates[2].existingTransaction?.date)
        assertTrue(candidates[0].isRecommended)
    }

    @Test
    fun testPostingMetadataFormatAndParseRoundtrip() {
        val originalLedger = """
2026-01-15 * "Apple Store" "MacBook Pro"
  Assets:Checking                 -2499.00 USD
    date: 2026-01-15
    source_desc: "APPLE STORE #R102 POS"
    document: "statements/2026-01.pdf"
    page_num: 1
    bbox: [100, 150, 120, 450]
  Expenses:Electronics             2499.00 USD
""".trimIndent()

        val parsed = BeancountEngine.parseLedger("TestLedger", originalLedger)
        assertEquals(1, parsed.transactions.size)
        val txn = parsed.transactions[0]
        val checkingPosting = txn.postings[0]
        assertEquals("2026-01-15", checkingPosting.metadata?.duplicateSource)
        assertEquals("APPLE STORE #R102 POS", checkingPosting.metadata?.sourceDesc)
        assertEquals("statements/2026-01.pdf", checkingPosting.metadata?.document)
        assertEquals(1, checkingPosting.metadata?.pageNum)
        assertEquals(100, checkingPosting.metadata?.bbox?.ymin)

        val formatted = BeancountFormatter.formatTransaction(txn)
        assertTrue(formatted.contains("date: 2026-01-15"))
        assertTrue(formatted.contains("source_desc: \"APPLE STORE #R102 POS\""))
        assertTrue(formatted.contains("document: \"statements/2026-01.pdf\""))
        assertTrue(formatted.contains("page_num: 1"))
        assertTrue(formatted.contains("bbox: [100, 150, 120, 450]"))
    }

    @Test
    fun testCrossAccountTransferCompleteCycle() {
        // Step 1: Account A is imported and confirmed, counter leg is left as Expenses:FIXME
        val initialTxnText = """
2026-01-15 * "Transfer to Savings" "Monthly savings"
  Assets:BankA:Checking           -500.00 USD
    date: 2026-01-15
    source_desc: "ONLINE TRANSFER OUT 500"
  Expenses:FIXME                   500.00 USD
""".trimIndent()

        val parsedInitial = BeancountEngine.parseLedger("TestLedger", initialTxnText)
        val reconciler = BeancountReconciler(dateToleranceDays = 5)

        // Step 2: Account B statement arrives with incoming 500 USD
        val incomingBankBTxn = PendingTransaction(
            id = "pending_bank_b_500",
            date = "2026-01-16", // 1 day settlement delay
            payee = "BANK B TRANSFER IN",
            narration = "Deposit from Checking",
            knownPosting = BeancountPosting("Assets:BankB:Savings", 500.00, "USD"),
            predictedPosting = BeancountPosting("Assets:BankA:Checking", -500.00, "USD"),
            rawSourceText = "ONLINE TRANSFER IN 500"
        )

        val candidates = reconciler.findCandidates(incomingBankBTxn, parsedInitial.transactions)
        assertEquals(1, candidates.size)
        val candidate = candidates[0]

        // Proposed merged transaction should replace Expenses:FIXME with Assets:BankB:Savings + metadata
        val merged = candidate.proposedMergedTransaction
        assertEquals(2, merged.postings.size)

        val bankAPosting = merged.postings.first { it.account == "Assets:BankA:Checking" }
        assertEquals(-500.00, bankAPosting.number!!, 0.001)
        assertEquals("ONLINE TRANSFER OUT 500", bankAPosting.metadata?.sourceDesc)

        val bankBPosting = merged.postings.first { it.account == "Assets:BankB:Savings" }
        assertEquals(500.00, bankBPosting.number!!, 0.001)
        assertEquals("ONLINE TRANSFER IN 500", bankBPosting.metadata?.sourceDesc)
        assertEquals("2026-01-16", bankBPosting.metadata?.duplicateSource)

        // Check diff: Expenses:FIXME is removed, Assets:BankB:Savings is added
        assertTrue(candidate.diffLines.any { it.isRemoved && it.text.contains("Expenses:FIXME") })
        assertTrue(candidate.diffLines.any { it.isAdded && it.text.contains("Assets:BankB:Savings") })
    }

    @Test
    fun testOnlySourceAccountReceivesConfirmationMetadata() {
        val reconciler = BeancountReconciler()
        val pending = PendingTransaction(
            id = "tx-1",
            date = "2026-01-12",
            payee = "STARBUCKS STORE #10423",
            narration = "Mobile Order Seattle WA",
            knownPosting = BeancountPosting(
                account = "Assets:BofA:Checking",
                number = -5.75,
                currency = "USD"
            ),
            predictedPosting = BeancountPosting(
                account = "Expenses:Groceries",
                number = 5.75,
                currency = "USD"
            ),
            rawSourceText = "STARBUCKS STORE #10423 Mobile Order Seattle WA"
        )

        val txn = reconciler.buildNewTransaction(pending, "Expenses:Groceries")
        val formatted = BeancountFormatter.formatTransaction(txn)

        // Assets:BofA:Checking MUST have date and source_desc metadata
        val checkingPosting = txn.postings.first { it.account == "Assets:BofA:Checking" }
        assertEquals("2026-01-12", checkingPosting.metadata?.duplicateSource)
        assertEquals("STARBUCKS STORE #10423 Mobile Order Seattle WA", checkingPosting.metadata?.sourceDesc)

        // Expenses:Groceries MUST NOT have confirmation metadata
        val expensePosting = txn.postings.first { it.account == "Expenses:Groceries" }
        assertTrue(expensePosting.metadata == null || (expensePosting.metadata?.sourceDesc.isNullOrBlank() && expensePosting.metadata?.duplicateSource.isNullOrBlank()))

        // Verify the formatted Beancount text has metadata indented ONLY under Assets:BofA:Checking
        val lines = formatted.lines()
        val expenseLineIdx = lines.indexOfFirst { it.contains("Expenses:Groceries") }
        assertTrue(expenseLineIdx >= 0)
        // Next line after Expenses:Groceries must not be metadata
        if (expenseLineIdx + 1 < lines.size) {
            val nextLine = lines[expenseLineIdx + 1]
            assertTrue(!nextLine.trim().startsWith("date:") && !nextLine.trim().startsWith("source_desc:"))
        }
    }

    @Test
    fun testExpenseAccountNeverMatchesAsCandidateNorReceivesMetadata() {
        val ledgerWithConfirmedCheckingAndUnconfirmedExpense = """
2026-01-12 * "STARBUCKS STORE #10423" "Mobile Order Seattle WA"
  Assets:BofA:Checking           -5.75 USD
    date: 2026-01-12
    source_desc: "STARBUCKS STORE #10423 Mobile Order Seattle WA"
  Expenses:Groceries              5.75 USD
""".trimIndent()

        val parsed = BeancountEngine.parseLedger("TestLedger", ledgerWithConfirmedCheckingAndUnconfirmedExpense)
        val reconciler = BeancountReconciler()

        val pending = PendingTransaction(
            id = "tx-1",
            date = "2026-01-12",
            payee = "STARBUCKS STORE #10423",
            narration = "Mobile Order Seattle WA",
            knownPosting = BeancountPosting(
                account = "Assets:BofA:Checking",
                number = -5.75,
                currency = "USD"
            ),
            predictedPosting = BeancountPosting(
                account = "Expenses:Groceries",
                number = 5.75,
                currency = "USD"
            ),
            rawSourceText = "STARBUCKS STORE #10423 Mobile Order Seattle WA"
        )

        // 1. Candidate search must return 0 candidates because Assets:BofA:Checking is already confirmed
        // and Expenses:Groceries is NOT an eligible matching account for a bank statement leg.
        val candidates = reconciler.findCandidates(pending, parsed.transactions)
        assertEquals(0, candidates.size)

        // 2. Even if buildMergedTransaction is forced, Expenses:Groceries must NEVER receive metadata
        val existingTx = parsed.transactions[0]
        val merged = reconciler.buildMergedTransaction(pending, existingTx)
        val expensePosting = merged.postings.first { it.account == "Expenses:Groceries" }
        assertTrue(expensePosting.metadata == null || expensePosting.metadata?.sourceDesc.isNullOrBlank())
        val formattedMerged = BeancountFormatter.formatTransaction(merged)
        val lines = formattedMerged.lines()
        val expenseIdx = lines.indexOfFirst { it.contains("Expenses:Groceries") }
        assertTrue(expenseIdx >= 0)
        if (expenseIdx + 1 < lines.size) {
            val nextLine = lines[expenseIdx + 1]
            assertTrue(!nextLine.trim().startsWith("date:") && !nextLine.trim().startsWith("source_desc:"))
        }
    }
}
