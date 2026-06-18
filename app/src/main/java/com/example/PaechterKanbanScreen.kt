package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.db.DamageReport
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

// Helper data class representing a single historical follow-up event
data class FollowUp(
    val timestamp: Long,
    val note: String,
    val status: String
)

// Parse previous follow-ups from JSON string
fun parseFollowUpHistory(jsonStr: String?): List<FollowUp> {
    if (jsonStr.isNullOrEmpty()) return emptyList()
    return try {
        val array = JSONArray(jsonStr)
        val list = mutableListOf<FollowUp>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                FollowUp(
                    timestamp = obj.getLong("timestamp"),
                    note = obj.getString("note"),
                    status = obj.getString("status")
                )
            )
        }
        list.sortedByDescending { it.timestamp }
    } catch (e: Exception) {
        emptyList()
    }
}

// Write the follow-up history back to JSON string
fun serializeFollowUpHistory(list: List<FollowUp>): String {
    val array = JSONArray()
    list.forEach {
        val obj = JSONObject()
        obj.put("timestamp", it.timestamp)
        obj.put("note", it.note)
        obj.put("status", it.status)
        array.put(obj)
    }
    return array.toString()
}

// Format milliseconds to beautiful date
fun formatTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

// Compile a friendly "3 Tage her" / "Heute" elapsed time string
fun getElapsedTimeDescription(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    return when {
        days > 0 -> "vor $days Tag(en)"
        hours > 0 -> "vor $hours Std."
        else -> "gerade eben"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaechterKanbanScreen(viewModel: MainViewModel) {
    val reports by viewModel.allReports.collectAsState()
    val statuses = listOf("Neu", "In Bearbeitung", "Erledigt")

    // Filter/Sort State:
    // null = Standard (creation date)
    // true = highest elapsed time first (stagnating longest - "Dringlichkeit hoch")
    // false = lowest elapsed time first (recently worked on - "Kürzlich bearbeitet")
    var sortByStagnation by remember { mutableStateOf<Boolean?>(null) }
    
    // Search query for damage reports:
    var searchQuery by remember { mutableStateOf("") }

    // Detail dialog state
    var selectedReportForFollowUp by remember { mutableStateOf<DamageReport?>(null) }

    // Selected Column Tab State for mobile/compact views
    var selectedTabIdx by remember { mutableStateOf(0) }

    // Helper to evaluate active check-up timestamp (uses last follow-up, or falls back to report creation date)
    val activeTimestampOf: (DamageReport) -> Long = {
        it.lastFollowUpTimestamp ?: it.timestamp
    }

    // Processed reports with filters and sorting
    val processedReports = remember(reports, sortByStagnation, searchQuery) {
        val filtered = if (searchQuery.isBlank()) {
            reports
        } else {
            reports.filter {
                it.type.contains(searchQuery, ignoreCase = true) ||
                it.animal.contains(searchQuery, ignoreCase = true) ||
                it.location.contains(searchQuery, ignoreCase = true) ||
                it.notes.contains(searchQuery, ignoreCase = true)
            }
        }
        
        when (sortByStagnation) {
            true -> filtered.sortedBy { activeTimestampOf(it) } // Oldest active timestamp first (MAX stagnation/elapsed time since last check)
            false -> filtered.sortedByDescending { activeTimestampOf(it) } // Newest active timestamp first (recently checked first)
            null -> filtered
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // TOP HEADER BAR & CONTROL PANEL
        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 2.dp,
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Meine Schäden",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Vorgänge weisen und Begutachtungen dokumentieren.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // SEARCH BAR
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Nach Wild, Ort, Notiz suchen...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // SORTING SELECTOR ROW (Dringlichkeit / Stagnation)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sortierung:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    FilterChip(
                        selected = sortByStagnation == null,
                        onClick = { sortByStagnation = null },
                        label = { Text("Standard") }
                    )
                    
                    FilterChip(
                        selected = sortByStagnation == true,
                        onClick = { sortByStagnation = true },
                        label = { Text("⚠️ Inaktivität") },
                        leadingIcon = if (sortByStagnation == true) {
                            { Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(12.dp)) }
                        } else null
                    )

                    FilterChip(
                        selected = sortByStagnation == false,
                        onClick = { sortByStagnation = false },
                        label = { Text("🕒 Kürzliche") },
                        leadingIcon = if (sortByStagnation == false) {
                            { Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(12.dp)) }
                        } else null
                    )
                }
            }
        }

        // RESPONSIVE ADAPTIVE KANBAN BOARD VIEWPORT
        BoxWithConstraints(modifier = Modifier.fillMaxSize().weight(1f)) {
            val isWideScreen = maxWidth > 650.dp
            
            if (isWideScreen) {
                // RENDER TRADITIONAL 3 COLUMNS SIDE-BY-SIDE ON WIDE SCREENS
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    statuses.forEach { colStatus ->
                        val columnList = processedReports.filter { it.status == colStatus }
                        
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            // Column Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = colStatus,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), shape = CircleShape)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = columnList.size.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
                            Spacer(Modifier.height(8.dp))

                            KanbanColumnList(
                                columnList = columnList,
                                currentStatus = colStatus,
                                onCardClick = { selectedReportForFollowUp = it },
                                viewModel = viewModel
                            )
                        }
                    }
                }
            } else {
                // MOBILE / COMPACT SCREEN TABBED LAYOUT TO PREVENT CROWDING & SQUEEZING
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = selectedTabIdx,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        statuses.forEachIndexed { idx, colStatus ->
                            val count = processedReports.count { it.status == colStatus }
                            Tab(
                                selected = selectedTabIdx == idx,
                                onClick = { selectedTabIdx = idx },
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(colStatus, style = MaterialTheme.typography.titleSmall)
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (selectedTabIdx == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = CircleShape
                                                )
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selectedTabIdx == idx) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                            .padding(12.dp)
                    ) {
                        val activeStatus = statuses[selectedTabIdx]
                        val columnList = processedReports.filter { it.status == activeStatus }

                        KanbanColumnList(
                            columnList = columnList,
                            currentStatus = activeStatus,
                            onCardClick = { selectedReportForFollowUp = it },
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }

    // MODAL DIALOG DISPLAYING CRITICAL HISTORY & ADDING ACTIVE FOLLOW-UPS
    selectedReportForFollowUp?.let { report ->
        DetailFollowUpModal(
            report = report,
            onDismiss = { selectedReportForFollowUp = null },
            onSaveFollowUp = { updated ->
                viewModel.updateReport(updated)
                // keep the dialog updated with the newest version of report to prevent state discrepancy
                selectedReportForFollowUp = updated
            }
        )
    }
}

@Composable
fun KanbanColumnList(
    columnList: List<DamageReport>,
    currentStatus: String,
    onCardClick: (DamageReport) -> Unit,
    viewModel: MainViewModel
) {
    if (columnList.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Keine Berichte",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(columnList, key = { it.id }) { report ->
                KanbanCard(
                    report = report,
                    onMoveLeft = {
                        val newStatus = when (currentStatus) {
                            "In Bearbeitung" -> "Neu"
                            "Erledigt" -> "In Bearbeitung"
                            else -> currentStatus
                        }
                        viewModel.updateReportStatus(report, newStatus)
                    },
                    onMoveRight = {
                        val newStatus = when (currentStatus) {
                            "Neu" -> "In Bearbeitung"
                            "In Bearbeitung" -> "Erledigt"
                            else -> currentStatus
                        }
                        viewModel.updateReportStatus(report, newStatus)
                    },
                    onDelete = {
                        viewModel.deleteReport(report.id)
                    },
                    onClick = { onCardClick(report) },
                    canMoveLeft = currentStatus != "Neu",
                    canMoveRight = currentStatus != "Erledigt"
                )
            }
        }
    }
}

@Composable
fun KanbanCard(
    report: DamageReport,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    canMoveLeft: Boolean,
    canMoveRight: Boolean
) {
    val activeTimestamp = report.lastFollowUpTimestamp ?: report.timestamp
    val elapsedDays = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - activeTimestamp)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.type,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                // Show urgency accent if elapsed time is highly high
                if (elapsedDays >= 7 && report.status != "Erledigt") {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "⚠ Stagnation",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(6.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Nature, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                Text(
                    text = "Tierart: ${report.animal}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                Text(
                    text = "Ort: ${report.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // STYLISH CARD SECTION DEDICATED TO DETAILED FOLLOW-UP ELAPSED TIMELINE STATS
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (report.followUpCount == 0) "Bisher keine Begutachtung" else "${report.followUpCount}. Begutachtung",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        
                        val activeTs = report.lastFollowUpTimestamp ?: report.timestamp
                        Text(
                            text = getElapsedTimeDescription(activeTs),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (elapsedDays >= 7 && report.status != "Erledigt") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Spacer(Modifier.height(4.dp))
                    
                    val dateFormatted = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(report.lastFollowUpTimestamp ?: report.timestamp))
                    Text(
                        text = "Letzte Aktion: $dateFormatted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            if (report.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = report.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }

            // QUICK ACTIONS COLUMN BOTTOM CONTROLLER BAR
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Löschen",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (canMoveLeft) {
                        IconButton(
                            onClick = onMoveLeft,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "Zurück schieben",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canMoveRight) {
                        IconButton(
                            onClick = onMoveRight,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowForward,
                                contentDescription = "Weiter schieben",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

// TIMELINE DIALOG MODAL SHOWING PREVIOUS DETAILS & RECENT FOLLOW-UP ACTIONS
@Composable
fun DetailFollowUpModal(
    report: DamageReport,
    onDismiss: () -> Unit,
    onSaveFollowUp: (DamageReport) -> Unit
) {
    val scrollState = rememberScrollState()
    
    // Values representing historical follow ups list
    val history = remember(report.followUpHistoryJson) {
        parseFollowUpHistory(report.followUpHistoryJson)
    }

    // Input States for New Follow-up action:
    var actionNote by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(report.status) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // TITLE BAR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = report.type,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Vorgangsbegutachtung & Protokollverlauf",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Schließen")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // WRAPPED LIST IN VERTICAL SCROLL
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. CORE DISPATCH RECORD DETAILS
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Verursacher:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                                Text(report.animal, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f))
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Ort:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                                Text(report.location, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f))
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Datum erfasst:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                                Text(formatTimestamp(report.timestamp), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f))
                            }
                            report.estimatedDamage?.let { damage ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("Schadenssumme:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                                    Text("${String.format("%.2f", damage)} €", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(0.6f))
                                }
                            }
                        }
                    }

                    // 2. TIMELINE HISTORIC CHRONOLOGY
                    Text(
                        text = "Maßnahmen-Verlauf (${history.size} Schritte)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    if (history.isEmpty()) {
                        Text(
                            text = "Bisher wurden keine Begutachtungen oder Maßnahmen für diesen Schaden im Verlauf eingetragen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                        )
                    } else {
                        // RENDER HISTORICAL ELEMENTS CHRONOLOGICALLY
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            history.forEachIndexed { index, step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Bullet Timeline Node Visualizer
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(24.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .background(MaterialTheme.colorScheme.primary, shape = CircleShape)
                                        )
                                        if (index < history.size - 1) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(48.dp)
                                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                            )
                                        }
                                    }
                                    
                                    // Text Content Card
                                    Card(
                                        modifier = Modifier.weight(1f),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = formatTimestamp(step.timestamp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surface,
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                                ) {
                                                    Text(
                                                        text = step.status,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = step.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. ACTION FORM: ADD NEW FOLLOW-UP
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Nachuntersuchung / Maßnahme hinzufügen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            OutlinedTextField(
                                value = actionNote,
                                onValueChange = { actionNote = it },
                                label = { Text("Was wurde am Schadensort unternommen/geprüft?") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                shape = RoundedCornerShape(10.dp)
                            )

                            // Cohesive Status Advancement selection in form
                            Text(
                                text = "Vorgangsbearbeitung anpassen:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Neu", "In Bearbeitung", "Erledigt").forEach { statusPill ->
                                    val isSel = selectedStatus == statusPill
                                    Button(
                                        onClick = { selectedStatus = statusPill },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        contentPadding = PaddingValues(vertical = 4.dp)
                                    ) {
                                        Text(statusPill, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = {
                                    if (actionNote.isNotBlank()) {
                                        val newFollowUp = FollowUp(
                                            timestamp = System.currentTimeMillis(),
                                            note = actionNote.trim(),
                                            status = selectedStatus
                                        )
                                        val updatedList = parsedHistoryAppend(history, newFollowUp)
                                        val updatedReport = report.copy(
                                            followUpCount = report.followUpCount + 1,
                                            lastFollowUpTimestamp = newFollowUp.timestamp,
                                            followUpHistoryJson = serializeFollowUpHistory(updatedList),
                                            status = selectedStatus
                                        )
                                        onSaveFollowUp(updatedReport)
                                        actionNote = ""
                                    }
                                },
                                enabled = actionNote.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Aktion dokumentieren & sichern")
                            }
                        }
                    }
                }
            }
        }
    }
}

// Append new item to history helper function
private fun parsedHistoryAppend(currentList: List<FollowUp>, newEvent: FollowUp): List<FollowUp> {
    return currentList + newEvent
}
