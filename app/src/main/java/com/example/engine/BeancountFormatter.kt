package com.example.engine

import com.example.data.model.BeancountPosting
import com.example.data.model.BeancountTransaction
import com.example.data.model.CandidateDiffLine
import com.github.difflib.DiffUtils
import java.util.Locale

object BeancountFormatter {

    fun formatTransaction(txn: BeancountTransaction): String {
        val sb = StringBuilder()

        // 1. Transaction Header
        val header = when {
            txn.payee.isNotBlank() && txn.narration.isNotBlank() ->
                "${txn.date} ${txn.flag} \"${txn.payee}\" \"${txn.narration}\""
            txn.payee.isNotBlank() ->
                "${txn.date} ${txn.flag} \"${txn.payee}\""
            txn.narration.isNotBlank() ->
                "${txn.date} ${txn.flag} \"${txn.narration}\""
            else ->
                "${txn.date} ${txn.flag}"
        }
        sb.append(header)

        // 2. Postings and Associated Metadata
        for (posting in txn.postings) {
            sb.append("\n")
            val numStr = if (posting.number != null) {
                String.format(Locale.US, "%10.2f %s", posting.number, posting.currency)
            } else {
                posting.currency
            }
            sb.append(String.format(Locale.US, "  %-30s %s", posting.account, numStr))

            posting.metadata?.let { meta ->
                if (!meta.duplicateSource.isNullOrBlank()) {
                    sb.append("\n    date: ${meta.duplicateSource}")
                }
                if (!meta.sourceDesc.isNullOrBlank()) {
                    sb.append("\n    source_desc: \"${meta.sourceDesc}\"")
                }
                if (!meta.document.isNullOrBlank()) {
                    sb.append("\n    document: \"${meta.document}\"")
                }
                if (meta.pageNum != null) {
                    sb.append("\n    page_num: ${meta.pageNum}")
                }
                if (meta.bbox != null) {
                    sb.append("\n    bbox: [${meta.bbox.ymin}, ${meta.bbox.xmin}, ${meta.bbox.ymax}, ${meta.bbox.xmax}]")
                }
            }
        }

        return sb.toString()
    }

    /**
     * Computes line-by-line unified diff between two stringified Beancount transactions
     * using the java-diff-utils library (com.github.difflib.DiffUtils).
     */
    fun computeDiff(oldText: String, newText: String): List<CandidateDiffLine> {
        val oldLines = if (oldText.isBlank()) emptyList() else oldText.lines().map { it.trimEnd() }.filter { it.isNotEmpty() }
        val newLines = if (newText.isBlank()) emptyList() else newText.lines().map { it.trimEnd() }.filter { it.isNotEmpty() }

        if (oldLines.isEmpty()) {
            return newLines.map { line ->
                val formatted = if (line.startsWith("  ")) {
                    "+ " + line.substring(2)
                } else {
                    "+ $line"
                }
                CandidateDiffLine(
                    text = formatted,
                    isAdded = true,
                    isRemoved = false,
                    isHeader = !line.startsWith(" ")
                )
            }
        }

        val patch = DiffUtils.diff(oldLines, newLines)
        val diffLines = mutableListOf<CandidateDiffLine>()
        var currentOldIdx = 0

        for (delta in patch.deltas) {
            val sourcePos = delta.source.position

            // 1. Output unchanged lines up to delta position
            while (currentOldIdx < sourcePos && currentOldIdx < oldLines.size) {
                val line = oldLines[currentOldIdx]
                diffLines.add(
                    CandidateDiffLine(
                        text = line,
                        isAdded = false,
                        isRemoved = false,
                        isHeader = !line.startsWith(" ")
                    )
                )
                currentOldIdx++
            }

            // 2. Output deleted lines (-)
            for (delLine in delta.source.lines) {
                val formatted = if (delLine.startsWith("  ")) {
                    "- " + delLine.substring(2)
                } else {
                    "- $delLine"
                }
                diffLines.add(
                    CandidateDiffLine(
                        text = formatted,
                        isAdded = false,
                        isRemoved = true,
                        isHeader = !delLine.startsWith(" ")
                    )
                )
                currentOldIdx++
            }

            // 3. Output inserted lines (+)
            for (insLine in delta.target.lines) {
                val formatted = if (insLine.startsWith("  ")) {
                    "+ " + insLine.substring(2)
                } else {
                    "+ $insLine"
                }
                diffLines.add(
                    CandidateDiffLine(
                        text = formatted,
                        isAdded = true,
                        isRemoved = false,
                        isHeader = !insLine.startsWith(" ")
                    )
                )
            }
        }

        // 4. Output remaining unchanged lines
        while (currentOldIdx < oldLines.size) {
            val line = oldLines[currentOldIdx]
            diffLines.add(
                CandidateDiffLine(
                    text = line,
                    isAdded = false,
                    isRemoved = false,
                    isHeader = !line.startsWith(" ")
                )
            )
            currentOldIdx++
        }

        return diffLines
    }
}

