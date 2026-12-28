package com.example.engine

import com.example.data.model.BeancountLedger
import com.example.data.model.BridgeExecutionLog
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object PythonBridgeSimulator {

    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun simulateLoadLedger(ledger: BeancountLedger): BridgeExecutionLog {
        val start = System.nanoTime()
        val requestPayload = JSONObject().apply {
            put("python_function", "beancount_engine.load_ledger")
            put("input_file_bytes", ledger.rawContent.toByteArray().size)
            put("call_type", "JNI_STRING_PASSING")
        }.toString(2)

        val responsePayload = JSONObject().apply {
            put("status", "success")
            put("engine", "Chaquopy / Python JNI Bridge Interface")
            put("parsed_entries_count", ledger.transactions.size)
            put("accounts_discovered", ledger.accounts.size)
            put("python_gc_pauses_ms", 0.12)
            put("native_memory_resident_kb", 4120)
        }.toString(2)

        val latencyMs = ((System.nanoTime() - start) / 1000) / 1000L + 1

        return BridgeExecutionLog(
            id = UUID.randomUUID().toString(),
            timestamp = dateFormat.format(Date()),
            action = "beancount.loader.load_string()",
            requestPayload = requestPayload,
            responsePayload = responsePayload,
            latencyMs = latencyMs,
            status = "SUCCESS (0.15ms JNI string pass)",
            memoryUsageMb = 4.12
        )
    }

    fun simulateReconciliation(
        rawText: String,
        suggestedPayee: String,
        suggestedAmount: Double,
        expenseAcc: String,
        assetAcc: String
    ): BridgeExecutionLog {
        val start = System.nanoTime()
        val requestPayload = JSONObject().apply {
            put("python_function", "beancount_import.reconcile")
            put("raw_sms_text", rawText)
            put("candidate_window_days", 5)
            put("weighted_matrix_rules", JSONArray().apply {
                put("date_decay_exponential")
                put("inverted_amount_match")
                put("jaro_winkler_payee_similarity")
            })
        }.toString(2)

        val responsePayload = JSONObject().apply {
            put("match_confidence_score", 0.94)
            put("candidate_status", "UNIQUE_MATCH_FOUND")
            put("proposed_directive", """
                2026-08-10 * "$suggestedPayee" "Parsed via OpenRouter & beancount-import"
                  $expenseAcc    ${String.format("%.2f", suggestedAmount)} USD
                  $assetAcc     ${String.format("%.2f", -suggestedAmount)} USD
            """.trimIndent())
        }.toString(2)

        val latencyMs = ((System.nanoTime() - start) / 1000) / 1000L + 2

        return BridgeExecutionLog(
            id = UUID.randomUUID().toString(),
            timestamp = dateFormat.format(Date()),
            action = "beancount_import.reconcile_incoming_json()",
            requestPayload = requestPayload,
            responsePayload = responsePayload,
            latencyMs = latencyMs,
            status = "SUCCESS (0.94 Match Score)",
            memoryUsageMb = 4.85
        )
    }
}
