package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GlucoseConverter
import com.example.data.GlucoseReading
import com.example.data.UserGlucoseSettings
import com.example.ui.GlucoseDashboardMetrics
import com.example.ui.TimeRangeFilter
import com.example.ui.components.EmptyReadingsHeroCard
import com.example.ui.components.GlucoseStatusBadge
import com.example.ui.components.GlucoseTrendChartCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.ReadingRowCard
import com.example.ui.components.statusColorFor
import com.example.ui.formatPercentage
import com.example.ui.formatRelativeTime
import java.util.Locale

@Composable
fun OverviewScreen(
    metrics: GlucoseDashboardMetrics,
    settings: UserGlucoseSettings,
    selectedRange: TimeRangeFilter,
    onSelectRange: (TimeRangeFilter) -> Unit,
    onLogReadingClick: () -> Unit,
    onEditReadingClick: (GlucoseReading) -> Unit,
    onSeeAllHistoryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unit = settings.unit

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (metrics.allReadingsDesc.isEmpty()) {
            item {
                EmptyReadingsHeroCard(onAddClick = onLogReadingClick)
            }
        } else {
            metrics.latestReading?.let { latest ->
                item {
                    LatestReadingHeroCard(
                        reading = latest,
                        settings = settings,
                        onLogClick = onLogReadingClick
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeRangeFilter.entries.forEach { range ->
                        FilterChip(
                            selected = range == selectedRange,
                            onClick = { onSelectRange(range) },
                            label = { Text(range.label) },
                            modifier = Modifier.testTag("overview_range_${range.name}")
                        )
                    }
                }
            }

            item {
                GlucoseTrendChartCard(
                    readingsAsc = metrics.filteredReadingsAsc,
                    settings = settings
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val avgDisplay = metrics.averageMgDl?.let {
                        "${GlucoseConverter.formatValue(it, unit)} ${unit.shortLabel}"
                    } ?: "—"
                    val tirDisplay = if (metrics.timeInRange.totalCount > 0) {
                        formatPercentage(metrics.timeInRange.inRangePercent)
                    } else "—"

                    MetricStatTile(
                        label = "${selectedRange.label} Average",
                        value = avgDisplay,
                        subtitle = "${metrics.filteredReadingsDesc.size} readings logged",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = stringResource(R.string.label_time_in_range),
                        value = tirDisplay,
                        subtitle = "${metrics.timeInRange.inRangeCount} in target zone",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val spreadText = if (metrics.minMgDl != null && metrics.maxMgDl != null) {
                        "${GlucoseConverter.formatValue(metrics.minMgDl, unit)} – ${GlucoseConverter.formatValue(metrics.maxMgDl, unit)}"
                    } else "—"
                    val a1cText = metrics.estimatedA1cPercent?.let {
                        String.format(Locale.US, "%.1f%%", it)
                    } ?: "Need 3+ pts"

                    MetricStatTile(
                        label = "Low / High",
                        value = spreadText,
                        subtitle = unit.shortLabel,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = "Est. GMI (A1C)",
                        value = a1cText,
                        subtitle = if (metrics.estimatedA1cPercent != null) "Based on ${selectedRange.label} mean" else "Log more readings",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_recent_readings),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onSeeAllHistoryClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("see_all_history_button")
                    ) {
                        Text(text = stringResource(R.string.label_see_all))
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            items(
                items = metrics.allReadingsDesc.take(3),
                key = { it.id }
            ) { reading ->
                ReadingRowCard(
                    reading = reading,
                    settings = settings,
                    onEditClick = { onEditReadingClick(reading) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

@Composable
private fun LatestReadingHeroCard(
    reading: GlucoseReading,
    settings: UserGlucoseSettings,
    onLogClick: () -> Unit
) {
    val status = GlucoseConverter.classify(reading.valueInt, reading.mealContext, settings)
    val accent = statusColorFor(status)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(26.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("latest_reading_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.label_latest_reading),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${reading.mealContext.displayName} • ${formatRelativeTime(reading.effectiveTimeMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    GlucoseStatusBadge(status = status)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = GlucoseConverter.formatValue(reading.valueInt, settings.unit),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.unit.shortLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = onLogClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hero_log_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_log_reading))
                    }
                }
            }
        }
    }
}
