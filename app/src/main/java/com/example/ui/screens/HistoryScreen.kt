package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GlucoseConverter
import com.example.data.GlucoseReading
import com.example.data.MealContext
import com.example.data.UserGlucoseSettings
import com.example.ui.components.EmptyReadingsHeroCard
import com.example.ui.components.ReadingRowCard
import com.example.ui.formatDayHeader

@Composable
fun HistoryScreen(
    readingsDesc: List<GlucoseReading>,
    settings: UserGlucoseSettings,
    selectedContextFilter: MealContext?,
    onSelectContextFilter: (MealContext?) -> Unit,
    onLogReadingClick: () -> Unit,
    onEditReadingClick: (GlucoseReading) -> Unit,
    onDeleteReadingConfirmed: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    var readingPendingDelete by remember { mutableStateOf<GlucoseReading?>(null) }

    val filteredReadings = remember(readingsDesc, selectedContextFilter) {
        if (selectedContextFilter == null) readingsDesc
        else readingsDesc.filter { it.mealContext == selectedContextFilter }
    }

    val groupedByDay = remember(filteredReadings) {
        filteredReadings.groupBy { formatDayHeader(it.effectiveTimeMillis) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedContextFilter == null,
                    onClick = { onSelectContextFilter(null) },
                    label = { Text("All (${readingsDesc.size})") },
                    modifier = Modifier.testTag("history_ctx_all")
                )
                MealContext.entries.forEach { ctx ->
                    FilterChip(
                        selected = selectedContextFilter == ctx,
                        onClick = {
                            onSelectContextFilter(if (selectedContextFilter == ctx) null else ctx)
                        },
                        label = { Text(ctx.displayName) },
                        modifier = Modifier.testTag("history_ctx_${ctx.name}")
                    )
                }
            }
        }

        if (readingsDesc.isEmpty()) {
            item {
                EmptyReadingsHeroCard(onAddClick = onLogReadingClick)
            }
        } else if (filteredReadings.isEmpty()) {
            item {
                Text(
                    text = "No readings match the ${selectedContextFilter?.displayName ?: ""} filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            groupedByDay.forEach { (dayLabel, dayReadings) ->
                item(key = "header_$dayLabel") {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }
                items(
                    items = dayReadings,
                    key = { it.id }
                ) { reading ->
                    ReadingRowCard(
                        reading = reading,
                        settings = settings,
                        onEditClick = { onEditReadingClick(reading) },
                        onDeleteClick = { readingPendingDelete = reading }
                    )
                }
            }
            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }

    readingPendingDelete?.let { pending ->
        val displayVal = "${GlucoseConverter.formatValue(pending.valueInt, settings.unit)} ${settings.unit.shortLabel}"
        AlertDialog(
            onDismissRequest = { readingPendingDelete = null },
            title = { Text("Delete reading?") },
            text = {
                Text("Remove your $displayVal (${pending.mealContext.displayName}) reading from history?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReadingConfirmed(pending.id)
                        readingPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_reading_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { readingPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
