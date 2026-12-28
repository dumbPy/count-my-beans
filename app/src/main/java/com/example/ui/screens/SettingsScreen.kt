package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PdfPassword

@Composable
fun SettingsScreen(
    selectedPreset: String,
    onSelectPreset: (String) -> Unit,
    rawLedgerText: String,
    onUpdateRawText: (String) -> Unit,
    apiBaseUrl: String = "https://openrouter.ai/api/v1",
    onUpdateApiBaseUrl: (String) -> Unit = {},
    apiKey: String = "",
    onUpdateApiKey: (String) -> Unit = {},
    selectedModel: String = "google/gemini-2.5-flash",
    onUpdateSelectedModel: (String) -> Unit = {},
    pdfPasswords: List<PdfPassword> = emptyList(),
    onAddPdfPassword: (String, String) -> Unit = { _, _ -> },
    onRemovePdfPassword: (String) -> Unit = {}
) {
    var passwordNameInput by remember { mutableStateOf("") }
    var passwordValueInput by remember { mutableStateOf("") }

    var systemPrompt by remember {
        mutableStateOf(
            """
            You are a specialized plain-text financial accounting OCR engine.
            Extract transactions from document page images into JSON:
            [
              {
                "date": "YYYY-MM-DD",
                "payee": "Merchant or Entity Name",
                "narration": "Transaction details",
                "amount": 100.00,
                "currency": "USD"
              }
            ]
            """.trimIndent()
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Preset Ledger Switcher
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Active Beancount Ledger Preset",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedPreset == "MINIMAL",
                            onClick = { onSelectPreset("MINIMAL") },
                            label = { Text("Minimal 2-Account") },
                            modifier = Modifier.testTag("preset_minimal")
                        )
                        FilterChip(
                            selected = selectedPreset == "HOUSEHOLD",
                            onClick = { onSelectPreset("HOUSEHOLD") },
                            label = { Text("Household Ledger") },
                            modifier = Modifier.testTag("preset_household")
                        )
                    }
                }
            }
        }

        // OpenRouter / REST API Configuration
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "API Settings",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "AI Endpoint & API Key Configuration",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = apiBaseUrl,
                        onValueChange = onUpdateApiBaseUrl,
                        label = { Text("Base URL") },
                        placeholder = { Text("https://openrouter.ai/api/v1") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_api_base_url"),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = onUpdateApiKey,
                        label = { Text("API Key (User Configured - No Defaults)") },
                        placeholder = { Text("Enter your API Key here...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_api_key"),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Model Identifier",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "google/gemini-2.5-flash",
                            "anthropic/claude-3.5-sonnet",
                            "meta-llama/llama-3.3-70b-instruct"
                        ).forEach { model ->
                            FilterChip(
                                selected = selectedModel == model,
                                onClick = { onUpdateSelectedModel(model) },
                                label = { Text(model.substringAfter("/")) },
                                modifier = Modifier.testTag("chip_model_${model.substringAfter("/")}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = selectedModel,
                        onValueChange = onUpdateSelectedModel,
                        label = { Text("Custom Model ID") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_custom_model"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Security",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            Text(
                                text = "Calls REST API directly at configured Base URL without Gemini SDK.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // PDF Password Manager (Name and Value)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "PDF Passwords",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "PDF Password Manager",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Text(
                        text = "Passwords are stored securely and used automatically to try decoding encrypted PDF statements.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    pdfPasswords.forEach { pwd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = pwd.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Value: ${pwd.passwordMasked}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            IconButton(
                                onClick = { onRemovePdfPassword(pwd.id) },
                                modifier = Modifier.testTag("delete_pdf_pass_${pwd.id}")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Password",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = passwordNameInput,
                        onValueChange = { passwordNameInput = it },
                        label = { Text("Password Label / Name") },
                        placeholder = { Text("e.g. HDFC Bank Statement Password") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_pdf_pass_name"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = passwordValueInput,
                            onValueChange = { passwordValueInput = it },
                            label = { Text("Password Value") },
                            placeholder = { Text("e.g. PASS1234") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_pdf_pass_value"),
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                if (passwordNameInput.isNotBlank() && passwordValueInput.isNotBlank()) {
                                    onAddPdfPassword(passwordNameInput, passwordValueInput)
                                    passwordNameInput = ""
                                    passwordValueInput = ""
                                }
                            },
                            modifier = Modifier.testTag("btn_add_pdf_pass")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("Add")
                        }
                    }
                }
            }
        }

        // Direct Raw Beancount Plain-Text File Editor
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Beancount Raw Plain-Text File Editor",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = rawLedgerText,
                        onValueChange = onUpdateRawText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_raw_beancount"),
                        minLines = 8,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }
        }
    }
}

