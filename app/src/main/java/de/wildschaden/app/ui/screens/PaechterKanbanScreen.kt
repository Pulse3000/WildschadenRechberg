package de.wildschaden.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nature
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.data.local.FollowUp
import de.wildschaden.app.data.local.FollowUpCodec
import de.wildschaden.app.ui.viewmodel.MainViewModel
import java.util.Locale
import java.util.concurrent.TimeUnit

private fun formatKanbanTimestamp(timestamp: Long): String {
    return de.wildschaden.app.domain.DateFormats.formatDateTimeDe(timestamp)
}

private fun formatElapsedTime(timestamp: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diff = (nowMs - timestamp).coerceAtLeast(0L)
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    return when {
        days > 0 -> "vor $days Tag(en)"
        hours > 0 -> "vor $hours Std."
        else -> "gerade eben"
    }
}

@Composable
fun PaechterKanbanScreen(viewModel: MainViewModel) {
    val reports by viewModel.allReports.collectAsState()
    val statuses = DamageReport.ALL_STATUSES

    var sortByStagnation by remember { mutableStateOf<Boolean?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedReportForFollowUp by remember { mutableStateOf<DamageReport?>(null) }
    var selectedTabIdx by remember { mutableIntStateOf(0) }

    val activeTimestampOf: (DamageReport) -> Long = { it.lastFollowUpTimestamp ?: it.timestamp }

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
            true -> filtered.sortedBy { activeTimestampOf(it) }
            false -> filtered.sortedByDescending { activeTimestampOf(it) }
            null -> filtered
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
                Column {
                    Text(
                        text = "Meine Schäden",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Vorgänge zuweisen und Begutachtungen dokumentieren.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Nach Wild, Ort, Notiz suchen...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Suche leeren")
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
                        label = { Text("Inaktivität") },
                        leadingIcon = if (sortByStagnation == true) {
                            { Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null
                    )
                    FilterChip(
                        selected = sortByStagnation == false,
                        onClick = { sortByStagnation = false },
                        label = { Text("Kürzliche") },
                        leadingIcon = if (sortByStagnation == false) {
                            { Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            val isWideScreen = maxWidth > 650.dp
            if (isWideScreen) {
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
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = colStatus,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                            shape = CircleShape
                                        )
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
                            HorizontalDivider()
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
                                                    if (selectedTabIdx == idx) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                    shape = CircleShape
                                                )
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selectedTabIdx == idx) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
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

    selectedReportForFollowUp?.let { report ->
        DetailFollowUpDialog(
            report = report,
            onDismiss = { selectedReportForFollowUp = null },
            onSaveFollowUp = { updated ->
                viewModel.updateReport(updated)
                selectedReportForFollowUp = updated
            }
        )
    }
}

@Composable
private fun KanbanColumnList(
    columnList: List<DamageReport>,
    currentStatus: String,
    onCardClick: (DamageReport) -> Unit,
    viewModel: MainViewModel
) {
    if (columnList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Keine Berichte",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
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
                            DamageReport.STATUS_IN_PROGRESS -> DamageReport.STATUS_NEW
                            DamageReport.STATUS_DONE -> DamageReport.STATUS_IN_PROGRESS
                            else -> currentStatus
                        }
                        viewModel.updateReportStatus(report, newStatus)
                    },
                    onMoveRight = {
                        val newStatus = when (currentStatus) {
                            DamageReport.STATUS_NEW -> DamageReport.STATUS_IN_PROGRESS
                            DamageReport.STATUS_IN_PROGRESS -> DamageReport.STATUS_DONE
                            else -> currentStatus
                        }
                        viewModel.updateReportStatus(report, newStatus)
                    },
                    onDelete = { viewModel.deleteReport(report.id) },
                    onClick = { onCardClick(report) },
                    canMoveLeft = currentStatus != DamageReport.STATUS_NEW,
                    canMoveRight = currentStatus != DamageReport.STATUS_DONE
                )
            }
        }
    }
}

@Composable
private fun KanbanCard(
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

                if (elapsedDays >= 7 && report.status != DamageReport.STATUS_DONE) {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Stagnation",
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
                Icon(
                    Icons.Filled.Nature,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Tierart: ${report.animal}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Ort: ${report.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (report.followUpCount == 0) {
                                "Bisher keine Begutachtung"
                            } else {
                                "${report.followUpCount}. Begutachtung"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatElapsedTime(activeTimestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (elapsedDays >= 7 && report.status != DamageReport.STATUS_DONE) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val dateFormatted = remember(activeTimestamp) {
                        de.wildschaden.app.domain.DateFormats.formatDateDe(activeTimestamp)
                    }
                    Text(
                        text = "Letzte Aktion: $dateFormatted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (report.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = report.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Löschen",
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canMoveLeft) {
                        IconButton(onClick = onMoveLeft, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Zurück schieben",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canMoveRight) {
                        IconButton(onClick = onMoveRight, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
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

@Composable
private fun DetailFollowUpDialog(
    report: DamageReport,
    onDismiss: () -> Unit,
    onSaveFollowUp: (DamageReport) -> Unit
) {
    val scrollState = rememberScrollState()
    val history = remember(report.followUpHistoryJson) {
        FollowUpCodec.parse(report.followUpHistoryJson)
    }

    var actionNote by remember { mutableStateOf("") }
    var selectedStatus by remember(report.status) { mutableStateOf(report.status) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.type,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Vorgangsbegutachtung & Protokollverlauf",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Schließen")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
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
                                Text(formatKanbanTimestamp(report.timestamp), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f))
                            }
                            report.estimatedDamage?.let { damage ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("Schadenssumme:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                                    Text(
                                        String.format(Locale.GERMANY, "%,.2f €", damage),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(0.6f)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Maßnahmen-Verlauf (${history.size} Schritte)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (history.isEmpty()) {
                        Text(
                            text = "Bisher wurden keine Begutachtungen oder Maßnahmen im Verlauf eingetragen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            history.forEachIndexed { index, step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(20.dp)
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
                                                    .height(44.dp)
                                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                            )
                                        }
                                    }

                                    Card(
                                        modifier = Modifier.weight(1f),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = formatKanbanTimestamp(step.timestamp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surface,
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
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
                                            Text(text = step.note, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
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
                                shape = RoundedCornerShape(10.dp)
                            )

                            Text(
                                text = "Vorgangsbearbeitung anpassen:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DamageReport.ALL_STATUSES.forEach { statusPill ->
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

                            Button(
                                onClick = {
                                    if (actionNote.isNotBlank()) {
                                        val newFollowUp = FollowUp(
                                            timestamp = System.currentTimeMillis(),
                                            note = actionNote.trim(),
                                            status = selectedStatus
                                        )
                                        val updatedList = history + newFollowUp
                                        val updatedReport = report.copy(
                                            followUpCount = report.followUpCount + 1,
                                            lastFollowUpTimestamp = newFollowUp.timestamp,
                                            followUpHistoryJson = FollowUpCodec.serialize(updatedList),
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
                                Icon(Icons.Filled.Add, contentDescription = null)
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
