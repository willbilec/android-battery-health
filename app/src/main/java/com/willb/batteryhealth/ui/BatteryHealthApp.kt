package com.willb.batteryhealth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.willb.batteryhealth.data.BatterySnapshot
import com.willb.batteryhealth.ui.theme.BatteryHealthTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun BatteryHealthApp(viewModel: BatteryHealthViewModel) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle().value

    BatteryHealthTheme {
        Scaffold { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Samsung Battery Health",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Battery health and cycle count from Android and Samsung data.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "Battery health and cycle count from Android and Samsung data."
                    },
                )

                uiState.snapshot?.let { snapshot ->
                    TopSummaryCard(snapshot)
                }

                StatusCard(
                    title = uiState.shizukuStatus.title,
                    detail = uiState.shizukuStatus.detail,
                )

                Button(
                    onClick = viewModel::refresh,
                    enabled = !uiState.isRefreshing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null)
                    Text(if (uiState.isRefreshing) "Refreshing" else "Refresh")
                }

                uiState.errorMessage?.let { message ->
                    StatusCard(title = "Refresh failed", detail = message)
                }

                uiState.snapshot?.let { snapshot ->
                    MainBatteryCard(snapshot)
                    SamsungDetailsCard(snapshot)
                    RawDetailsCard(snapshot)
                }
            }
        }
    }
}

@Composable
private fun TopSummaryCard(snapshot: BatterySnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SummaryTile(
                label = "Health",
                value = snapshot.samsungAsocPercent?.let { "$it%" } ?: snapshot.healthLabel ?: "Unavailable",
                source = if (snapshot.samsungAsocPercent != null) "Samsung dumpsys" else "Android API",
                modifier = Modifier.weight(1f),
            )
            SummaryTile(
                label = snapshot.cycleCountLabel,
                value = snapshot.cycleCount?.toString() ?: "Unavailable",
                source = snapshot.cycleCountSource,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    source: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "$label, $value. Source, $source."
        },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(source, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MainBatteryCard(snapshot: BatterySnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Main values",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            KeyValueRow("Battery level", snapshot.levelPercent?.let { "$it%" } ?: "Unavailable", "Android API")
            KeyValueRow("Status", snapshot.statusLabel ?: "Unavailable", "Android API")
            KeyValueRow("Health", snapshot.healthLabel ?: "Unavailable", "Android API")
            KeyValueRow(snapshot.cycleCountLabel, snapshot.cycleCount?.toString() ?: "Unavailable", snapshot.cycleCountSource)
            KeyValueRow("Temperature", snapshot.temperatureCelsius?.let { String.format("%.1f C", it) } ?: "Unavailable", "Android API")
            KeyValueRow("Voltage", snapshot.voltageVolts?.let { String.format("%.3f V", it) } ?: "Unavailable", "Android API")
            KeyValueRow("Charge counter", snapshot.chargeCounterMah?.let { String.format("%.0f mAh", it) } ?: "Unavailable", "Android API")
            Text(
                text = "Last refresh: ${DateFormat.getDateTimeInstance().format(Date(snapshot.refreshedAtMillis))}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SamsungDetailsCard(snapshot: BatterySnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Samsung details",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            KeyValueRow("Samsung ASOC", snapshot.samsungAsocPercent?.let { "$it%" } ?: "Unavailable", sourceFor(snapshot.samsungAsocPercent))
            KeyValueRow("mSavedBatteryUsage", snapshot.samsungUsageRaw?.toString() ?: "Unavailable", sourceFor(snapshot.samsungUsageRaw))
            KeyValueRow("Estimated cycles", snapshot.samsungEstimatedCycles?.let { String.format("%.2f", it) } ?: "Unavailable", sourceFor(snapshot.samsungEstimatedCycles))
            KeyValueRow("Battery BSOH", snapshot.samsungBsohPercent?.let { String.format("%.2f%%", it) } ?: "Unavailable", sourceFor(snapshot.samsungBsohPercent))
            KeyValueRow("First use date", snapshot.samsungFirstUseDate ?: "Unavailable", sourceFor(snapshot.samsungFirstUseDate))
        }
    }
}

@Composable
private fun RawDetailsCard(snapshot: BatterySnapshot) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Raw details",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Use this when Samsung field names change or you want to compare what Android and Shizuku returned.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "Use this section to compare raw Android and Samsung data."
                },
            )
            OutlinedButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide raw details" else "Show raw details")
            }
            if (expanded) {
                HorizontalDivider()
                Text(
                    "Android summary",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                RawBlock(snapshot.rawDetails.androidSummary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Privileged dumpsys battery",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                RawBlock(snapshot.rawDetails.privilegedDump ?: "Unavailable")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Sysfs probe summary",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                RawBlock(snapshot.rawDetails.sysfsSummary ?: "Unavailable")
            }
        }
    }
}

@Composable
private fun RawBlock(text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun StatusCard(title: String, detail: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "$title. $detail"
            },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String, source: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "$label, $value. Source, $source."
            },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
        Box(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = source,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun sourceFor(value: Any?): String {
    return if (value == null) "Unavailable" else "Samsung dumpsys"
}
