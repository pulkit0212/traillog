package dev.pulkit.traillog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.pulkit.traillog.R
import dev.pulkit.traillog.core.Report
import dev.pulkit.traillog.core.Severity

/** Stateless: everything it shows comes from [state], and every action goes back up. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: ReportsUiState,
    onAdd: (trail: String, note: String, severity: Severity) -> Unit,
    onResolvedChange: (id: String, resolved: Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOnlineChange: (Boolean) -> Unit,
    onTeammateEdit: () -> Unit,
    onMessageShown: () -> Unit,
) {
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    val message = state.message?.let { stringResource(it.textRes) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onMessageShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onRefresh, enabled = !state.syncing) {
                        Icon(Icons.Default.Refresh, stringResource(R.string.sync_now))
                    }
                    DemoMenu(state.online, onOnlineChange, onTeammateEdit)
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_report)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
            StatusBanner(state.online, state.pendingCount)
            when {
                state.loading -> Centered { CircularProgressIndicator() }
                state.reports.isEmpty() -> Centered { Text(stringResource(R.string.empty)) }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.reports, key = { it.id }) { report ->
                        ReportCard(report, onResolvedChange, Modifier.animateItem())
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddReportDialog(
            onDismiss = { showAdd = false },
            onSave = { trail, note, severity ->
                onAdd(trail, note, severity)
                showAdd = false
            },
        )
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun StatusBanner(online: Boolean, pendingCount: Int) {
    if (online && pendingCount == 0) return
    val waiting = pluralStringResource(R.plurals.waiting_to_upload, pendingCount, pendingCount)
    val text = when {
        online -> waiting
        pendingCount == 0 -> stringResource(R.string.offline)
        else -> stringResource(R.string.offline_with_pending, waiting)
    }
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ReportCard(
    report: Report,
    onResolvedChange: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = report.resolved,
                onCheckedChange = { onResolvedChange(report.id, it) },
            )
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(
                    text = report.note,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (report.resolved) TextDecoration.LineThrough else null,
                )
                Text(
                    text = stringResource(
                        R.string.trail_and_severity,
                        report.trail,
                        stringResource(report.severity.labelRes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (report.severity == Severity.HIGH && !report.resolved) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Text(
                text = stringResource(if (report.pending) R.string.status_pending else R.string.status_synced),
                style = MaterialTheme.typography.labelSmall,
                color = if (report.pending) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun AddReportDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Severity) -> Unit,
) {
    var trail by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var severity by rememberSaveable { mutableStateOf(Severity.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_report)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(trail, { trail = it }, label = { Text(stringResource(R.string.trail)) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.note)) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Severity.entries.forEach { option ->
                        FilterChip(
                            selected = option == severity,
                            onClick = { severity = option },
                            label = { Text(stringResource(option.labelRes)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(trail, note, severity) },
                enabled = trail.isNotBlank() && note.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun DemoMenu(
    online: Boolean,
    onOnlineChange: (Boolean) -> Unit,
    onTeammateEdit: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.demo_controls))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (online) R.string.go_offline else R.string.go_online)) },
                onClick = {
                    onOnlineChange(!online)
                    open = false
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.teammate_edit)) },
                onClick = {
                    onTeammateEdit()
                    open = false
                },
            )
        }
    }
}

private val Severity.labelRes: Int
    get() = when (this) {
        Severity.LOW -> R.string.severity_low
        Severity.MEDIUM -> R.string.severity_medium
        Severity.HIGH -> R.string.severity_high
    }

private val SyncMessage.textRes: Int
    get() = when (this) {
        SyncMessage.SAVED_ON_DEVICE -> R.string.message_saved_on_device
        SyncMessage.CONFLICT_RESOLVED -> R.string.message_conflict
    }

@Preview
@Composable
private fun ReportsScreenPreview() {
    TrailLogTheme {
        ReportsScreen(
            state = ReportsUiState(
                loading = false,
                online = false,
                reports = listOf(
                    Report("1", "Heron Loop", "Fallen birch near marker 4", Severity.HIGH, false, 0, pending = true),
                    Report("2", "Mossy Creek", "Boardwalk slippery after rain", Severity.LOW, true, 0),
                ),
            ),
            onAdd = { _, _, _ -> },
            onResolvedChange = { _, _ -> },
            onRefresh = {},
            onOnlineChange = {},
            onTeammateEdit = {},
            onMessageShown = {},
        )
    }
}
