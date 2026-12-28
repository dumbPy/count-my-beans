package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.ImporterScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.ReconcileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.LedgerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                BeancountApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeancountApp(
    viewModel: LedgerViewModel = viewModel()
) {
    val rawText by viewModel.rawText.collectAsState()
    val parsedLedger by viewModel.parsedLedger.collectAsState()
    val selectedPreset by viewModel.selectedPreset.collectAsState()
    val isProcessingAi by viewModel.isProcessingAi.collectAsState()

    val pendingTransaction by viewModel.pendingTransaction.collectAsState()
    val reconciliationCandidates by viewModel.reconciliationCandidates.collectAsState()

    val documents by viewModel.documents.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    val pendingDocsCount = documents.count { it.isPendingReconciliation }
    val unconfirmedCount = (parsedLedger?.transactions?.count { it.isUnconfirmed || it.flag == "!" } ?: 0) + pendingDocsCount

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Beancount Mobile",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Native Android Importer & Ledger Explorer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${parsedLedger?.parseTimeMs ?: 0}ms Engine",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF059669)
                            )
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    modifier = Modifier.testTag("tab_dashboard")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Book, contentDescription = "Journal") },
                    label = { Text("Journal") },
                    modifier = Modifier.testTag("tab_journal")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.FileUpload, contentDescription = "Importer") },
                    label = { Text("Importer") },
                    modifier = Modifier.testTag("tab_importer")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = {
                        if (pendingDocsCount > 0) {
                            BadgedBox(
                                badge = { Badge { Text("$pendingDocsCount") } }
                            ) {
                                Icon(Icons.Default.MergeType, contentDescription = "Reconcile")
                            }
                        } else {
                            Icon(Icons.Default.MergeType, contentDescription = "Reconcile")
                        }
                    },
                    label = { Text("Reconcile") },
                    modifier = Modifier.testTag("tab_reconcile")
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Folder, contentDescription = "Documents") },
                    label = { Text("Documents") },
                    modifier = Modifier.testTag("tab_documents")
                )
                NavigationBarItem(
                    selected = selectedTab == 5,
                    onClick = { selectedTab = 5 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    modifier = Modifier.testTag("tab_settings")
                )
            }
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> DashboardScreen(
                    ledger = parsedLedger,
                    onNavigateToReconcile = { selectedTab = 3 }
                )
                1 -> JournalScreen(
                    ledger = parsedLedger
                )
                2 -> ImporterScreen(
                    ledger = parsedLedger,
                    onRunIngestion = { fileNames, narrative ->
                        viewModel.ingestStatementFiles(fileNames, narrative)
                        selectedTab = 3 // Jump to Reconcile tab
                    },
                    isProcessing = isProcessingAi,
                    onNavigateToReconcile = { selectedTab = 3 }
                )
                3 -> ReconcileScreen(
                    viewModel = viewModel
                )
                4 -> DocumentsScreen(
                    viewModel = viewModel
                )
                5 -> SettingsScreen(
                    selectedPreset = selectedPreset,
                    onSelectPreset = { viewModel.loadPreset(it) },
                    rawLedgerText = rawText,
                    onUpdateRawText = { viewModel.updateRawText(it) }
                )
            }
        }
    }
}
