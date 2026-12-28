package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BeancountLedger

@Composable
fun ImporterScreen(
    ledger: BeancountLedger?,
    onRunIngestion: (fileNames: List<String>, narrative: String) -> Unit,
    isProcessing: Boolean,
    onNavigateToReconcile: () -> Unit
) {
    val selectedFiles = remember {
        mutableStateListOf(
            "statement_hdfc_may.pdf",
            "statement_bofa_checking_june.pdf"
        )
    }

    var customFileNameInput by remember { mutableStateOf("") }
    var sampleNarrativeText by remember {
        mutableStateOf("Checking statement with salary credit USD 3400.00, Landlord rent wire USD 1800.00, and Trader Joes grocery USD 142.80")
    }

    var showPromptPreview by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Multi-File Selection & Ingestion Dropzone
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = "Upload Statements",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(12.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Statement Batch Importer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Select multiple statement PDFs to import. AI will automatically predict the target account, generate the standardized filename, and extract bounding boxes for reconciliation.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Sample Statement Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedFiles.contains("statement_hdfc_may.pdf"),
                            onClick = {
                                if (selectedFiles.contains("statement_hdfc_may.pdf")) {
                                    selectedFiles.remove("statement_hdfc_may.pdf")
                                } else {
                                    selectedFiles.add("statement_hdfc_may.pdf")
                                }
                            },
                            label = { Text("+ HDFC Card PDF", fontSize = 11.sp) },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        FilterChip(
                            selected = selectedFiles.contains("savings_may_statement.pdf"),
                            onClick = {
                                if (selectedFiles.contains("savings_may_statement.pdf")) {
                                    selectedFiles.remove("savings_may_statement.pdf")
                                } else {
                                    selectedFiles.add("savings_may_statement.pdf")
                                }
                            },
                            label = { Text("+ Savings Bank PDF", fontSize = 11.sp) },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }

        // File Queue List Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Selected Files to Ingest (${selectedFiles.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (selectedFiles.isEmpty()) {
                        Text(
                            text = "No files selected. Add file names below to ingest.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            selectedFiles.forEach { fileName ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = null,
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.padding(end = 8.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = fileName,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                                Text(
                                                    text = "Account & canonical filename will be AI-predicted",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF0284C7)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { selectedFiles.remove(fileName) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = "Remove", tint = Color(0xFF94A3B8))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Add Custom File Name Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customFileNameInput,
                            onValueChange = { customFileNameInput = it },
                            placeholder = { Text("e.g. chase_statement_july.pdf", fontSize = 12.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_custom_file_name"),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (customFileNameInput.isNotBlank()) {
                                    selectedFiles.add(customFileNameInput.trim())
                                    customFileNameInput = ""
                                }
                            },
                            enabled = customFileNameInput.isNotBlank()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add")
                            Text("Add")
                        }
                    }
                }
            }
        }

        // Ingestion Run Execution Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Statement OCR / Text Narrative Input",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Optional OCR/SMS text to assist AI extraction:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = sampleNarrativeText,
                        onValueChange = { sampleNarrativeText = it },
                        label = { Text("Raw Statement Narrative") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_statement_text"),
                        minLines = 2
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isProcessing) {
                        Column {
                            Text(
                                text = "Extracting statement documents, predicting accounts & generating BBoxes...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    } else {
                        Button(
                            onClick = {
                                val filesToRun = if (selectedFiles.isNotEmpty()) selectedFiles.toList() else listOf("statement_default.pdf")
                                onRunIngestion(filesToRun, sampleNarrativeText)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_run_vision_llm"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                            Text("Run AI Extraction & File Queue")
                        }
                    }
                }
            }
        }

        // System Prompt Reference & look-my-beans Pattern Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPromptPreview = !showPromptPreview },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = "System Prompt",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(
                                text = "Beancount AI Ingestion Pipeline Architecture",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        Text(
                            text = if (showPromptPreview) "Hide" else "Show Details",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    AnimatedVisibility(visible = showPromptPreview) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = """
                                    • option "documents" "documents/"
                                    • AI predicts target account (e.g. Assets:Bank:Checking)
                                    • AI predicts canonical name (YYYY-MM-DD.account_name.pdf)
                                    • Files stored under documents/<AccountHierarchy>/
                                    • Extracted transactions include [ymin, xmin, ymax, xmax] BBoxes
                                    • Reconcile tab displays document queue -> opens PDF with clickable BBoxes
                                """.trimIndent(),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
