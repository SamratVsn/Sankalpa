package com.samratvsn.sankalpa.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.CompletedWorkItem
import com.samratvsn.sankalpa.domain.model.ProgressReport
import com.samratvsn.sankalpa.ui.components.displayLabel
import com.samratvsn.sankalpa.ui.components.parseRichText
import com.samratvsn.sankalpa.ui.components.progressLabel
import com.samratvsn.sankalpa.ui.share.ShareCardDialog
import com.samratvsn.sankalpa.ui.share.ShareTarget
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val committedKinds = listOf(CardKind.INTENTION, CardKind.TASK, CardKind.LEARNING)

@Composable
fun ProgressScreen(viewModel: ProgressViewModel = hiltViewModel()) {
    val report by viewModel.uiState.collectAsStateWithLifecycle()
    var showShare by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.progress_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.progress_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = { showShare = true },
                enabled = report.hasCommittedWork,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(stringResource(R.string.share_report))
            }
        }

        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        Spacer(Modifier.height(18.dp))

        when {
            report.generatedAt == 0L -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }
            !report.hasCommittedWork -> EmptyProgress()
            else -> ProgressBody(report)
        }
    }

    if (showShare && report.hasCommittedWork) {
        ShareCardDialog(
            target = ShareTarget.ProgressShare(report),
            onDismiss = { showShare = false },
        )
    }
}

@Composable
private fun EmptyProgress() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.progress_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.progress_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProgressBody(report: ProgressReport) {
    val colorScheme = MaterialTheme.colorScheme
    val percent = (report.completionRate * 100).roundToInt()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = percent.toString(),
            style = MaterialTheme.typography.displayLarge,
            color = colorScheme.onBackground,
        )
        Text(
            text = "%",
            style = MaterialTheme.typography.headlineMedium,
            color = colorScheme.primary,
            modifier = Modifier.padding(start = 2.dp, bottom = 10.dp),
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Text(
                text = stringResource(R.string.completion_rate),
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.progress_hero_sub, report.completed, report.committed),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    ProgressRule(
        fraction = report.completionRate.toFloat().coerceIn(0f, 1f),
        height = 4.dp,
    )

    Spacer(Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LedgerStat(
            value = report.completed.toString(),
            label = stringResource(R.string.progress_stat_finished),
            modifier = Modifier.weight(1f),
        )
        StatDivider()
        LedgerStat(
            value = report.open.toString(),
            label = stringResource(R.string.progress_stat_open),
            modifier = Modifier.weight(1f),
        )
        StatDivider()
        LedgerStat(
            value = report.completedLast7Days.toString(),
            label = stringResource(R.string.progress_stat_last_7_days),
            modifier = Modifier.weight(1f),
        )
    }

    Spacer(Modifier.height(12.dp))
    Text(
        text = if (report.completedLast7Days == 0) {
            stringResource(R.string.progress_week_none)
        } else {
            pluralStringResource(
                R.plurals.progress_week_summary,
                report.completedLast7Days,
                report.completedLast7Days,
            )
        },
        style = MaterialTheme.typography.bodyMedium,
        color = colorScheme.onSurfaceVariant,
    )

    Spacer(Modifier.height(18.dp))
    WeekChart(report)

    Spacer(Modifier.height(26.dp))
    SectionTitle(stringResource(R.string.progress_section_by_kind))
    Spacer(Modifier.height(4.dp))
    ByKindLedger(report)

    Spacer(Modifier.height(24.dp))
    SectionTitle(stringResource(R.string.progress_section_recent))
    Spacer(Modifier.height(4.dp))
    RecentCompleted(report)

    Spacer(Modifier.height(26.dp))
    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.18f))
    Spacer(Modifier.height(12.dp))
    Text(
        text = stringResource(R.string.progress_as_of, formatDate(report.generatedAt)),
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LedgerStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ProgressRule(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp,
) {
    val colorScheme = MaterialTheme.colorScheme
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(height / 2)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(colorScheme.primary, RoundedCornerShape(height / 2)),
            )
        }
    }
}

@Composable
private fun WeekChart(report: ProgressReport) {
    if (report.dailyCompletions.isEmpty()) return
    val colorScheme = MaterialTheme.colorScheme
    val maxCount = report.dailyCompletions.maxOf { it.count }.coerceAtLeast(1)
    val todayEpochDay = Instant.ofEpochMilli(report.generatedAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        report.dailyCompletions.forEach { day ->
            val isToday = day.epochDay == todayEpochDay
            val fraction = if (day.count == 0) {
                0f
            } else {
                (day.count.toFloat() / maxCount.toFloat()).coerceAtLeast(0.12f)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = if (day.count > 0) day.count.toString() else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.48f)
                            .fillMaxHeight()
                            .background(colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(3.dp)),
                    )
                    if (day.count > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.48f)
                                .fillMaxHeight(fraction)
                                .background(
                                    color = if (isToday) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.primary.copy(alpha = 0.55f)
                                    },
                                    shape = RoundedCornerShape(3.dp),
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dayInitial(day.epochDay),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) colorScheme.primary else colorScheme.onSurfaceVariant,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun ByKindLedger(report: ProgressReport) {
    val colorScheme = MaterialTheme.colorScheme
    val visibleKinds = committedKinds.mapNotNull { kind ->
        val progress = report.kindBreakdown[kind] ?: return@mapNotNull null
        if (progress.committed == 0) null else kind to progress
    }
    Column {
        visibleKinds.forEachIndexed { index, (kind, progress) ->
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = kind.progressLabel(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.progress_ratio, progress.completed, progress.committed),
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(7.dp))
                ProgressRule(
                    fraction = progress.rate.coerceIn(0f, 1f),
                    height = 3.dp,
                )
            }
            if (index != visibleKinds.lastIndex) {
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.12f))
            }
        }
    }
}

@Composable
private fun RecentCompleted(report: ProgressReport) {
    val colorScheme = MaterialTheme.colorScheme
    if (report.recentCompleted.isEmpty()) {
        Text(
            text = stringResource(R.string.progress_recent_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
        )
        return
    }
    val today = Instant.ofEpochMilli(report.generatedAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
    Column {
        report.recentCompleted.forEachIndexed { index, item ->
            RecentCompletedRow(item = item, today = today)
            if (index != report.recentCompleted.lastIndex) {
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.12f))
            }
        }
    }
}

@Composable
private fun RecentCompletedRow(item: CompletedWorkItem, today: LocalDate) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = colorScheme.primary.copy(alpha = 0.12f),
        ) {
            Text(
                text = item.kind.displayLabel(),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.primary,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = parseRichText(item.label),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = completedWhen(item.completedAt, today),
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun completedWhen(completedAt: Long, today: LocalDate): String {
    val day = Instant.ofEpochMilli(completedAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
    return when {
        day == today -> stringResource(R.string.progress_today)
        day == today.minusDays(1) -> stringResource(R.string.progress_yesterday)
        else -> formatShortDate(day)
    }
}

private fun formatShortDate(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

private fun formatDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))

private fun dayInitial(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay)
        .dayOfWeek
        .getDisplayName(TextStyle.NARROW, Locale.getDefault())
