package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GlucoseConverter
import com.example.data.MealContext
import com.example.data.UserGlucoseSettings
import com.example.ui.GlucoseDashboardMetrics
import com.example.ui.TimeRangeFilter
import com.example.ui.components.DailySpreadChartCard
import com.example.ui.components.EmptyReadingsHeroCard
import com.example.ui.components.GlucoseTrendChartCard
import com.example.ui.components.MealContextChartCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.TimeInRangeCard
import java.util.Locale

@Composable
fun AnalyticsScreen(
    metrics: GlucoseDashboardMetrics,
    settings: UserGlucoseSettings,
    selectedRange: TimeRangeFilter,
    selectedContextFilter: MealContext?,
    onSelectRange: (TimeRangeFilter) -> Unit,
    onSelectContextFilter: (MealContext?) -> Unit,
    onLogReadingClick: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val unit = settings.unit

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Time Window",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            modifier = Modifier.testTag("analytics_range_${range.name}")
                        )
                    }
                }

                Text(
                    text = "Meal Context",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedContextFilter == null,
                        onClick = { onSelectContextFilter(null) },
                        label = { Text("All") },
                        modifier = Modifier.testTag("analytics_ctx_all")
                    )
                    MealContext.entries.forEach { ctx ->
                        FilterChip(
                            selected = selectedContextFilter == ctx,
                            onClick = {
                                onSelectContextFilter(if (selectedContextFilter == ctx) null else ctx)
                            },
                            label = { Text(ctx.displayName) },
                            modifier = Modifier.testTag("analytics_ctx_${ctx.name}")
                        )
                    }
                }
            }
        }

        if (metrics.allReadingsDesc.isEmpty()) {
            item {
                EmptyReadingsHeroCard(onAddClick = onLogReadingClick)
            }
        } else {
            item {
                TimeInRangeCard(breakdown = metrics.timeInRange)
            }

            item {
                GlucoseTrendChartCard(
                    readingsAsc = metrics.filteredReadingsAsc,
                    settings = settings
                )
            }

            item {
                MealContextChartCard(
                    contextStats = metrics.contextStats,
                    settings = settings
                )
            }

            item {
                DailySpreadChartCard(
                    dailySpread = metrics.dailySpread,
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
                    val a1cDisplay = metrics.estimatedA1cPercent?.let {
                        String.format(Locale.US, "%.1f%%", it)
                    } ?: "—"

                    MetricStatTile(
                        label = "Window Mean",
                        value = avgDisplay,
                        subtitle = "${metrics.filteredReadingsDesc.size} readings",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = "Est. GMI (A1C)",
                        value = a1cDisplay,
                        subtitle = "ADAG formula (3+ pts)",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}
