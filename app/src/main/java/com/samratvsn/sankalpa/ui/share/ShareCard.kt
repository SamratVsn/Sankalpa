package com.samratvsn.sankalpa.ui.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.CardKind
import com.samratvsn.sankalpa.domain.model.ProgressReport
import com.samratvsn.sankalpa.ui.components.displayLabel
import com.samratvsn.sankalpa.ui.components.parseRichText
import com.samratvsn.sankalpa.ui.components.progressLabel
import com.samratvsn.sankalpa.ui.theme.ShareBark
import com.samratvsn.sankalpa.ui.theme.ShareClay
import com.samratvsn.sankalpa.ui.theme.ShareMoss
import com.samratvsn.sankalpa.ui.theme.ShareMuted
import com.samratvsn.sankalpa.ui.theme.ShareParchment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

sealed interface ShareTarget {
    data class CardShare(val card: Card) : ShareTarget
    data class ProgressShare(val report: ProgressReport) : ShareTarget
}

@Composable
fun ShareCardDialog(target: ShareTarget, onDismiss: () -> Unit) {
    val graphicsLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var exporting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val fileNamePrefix = remember(target) {
        when (target) {
            is ShareTarget.CardShare -> "card_${target.card.id.take(8)}"
            is ShareTarget.ProgressShare -> "progress_${target.report.generatedAt}"
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 5f)
                        .drawWithContent {
                            graphicsLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(graphicsLayer)
                        },
                ) {
                    // Fixed 1f font scale keeps the exported canvas from overflowing on large accessibility fonts.
                    val density = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(density = density.density, fontScale = 1f),
                    ) {
                        ShareCardContent(target)
                    }
                }
                if (failed) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.share_failed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !exporting,
                        onClick = {
                            scope.launch {
                                exporting = true
                                failed = false
                                try {
                                    val image = graphicsLayer.toImageBitmap()
                                    val result = ShareCardExporter.share(context, image, fileNamePrefix)
                                    if (result.isFailure) failed = true
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    failed = true
                                } finally {
                                    exporting = false
                                }
                            }
                        },
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.share))
                        }
                    }
                }
            }
        }
    }
}

private fun formatShareDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))

@Composable
private fun ShareCardContent(target: ShareTarget) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShareParchment),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(4.dp)
                    .background(ShareClay, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(16.dp))
            when (target) {
                is ShareTarget.CardShare -> CardShareBody(target.card)
                is ShareTarget.ProgressShare -> ProgressShareBody(target.report)
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (target) {
                        is ShareTarget.CardShare -> formatShareDate(target.card.createdAt)
                        is ShareTarget.ProgressShare -> formatShareDate(target.report.generatedAt)
                    },
                    color = ShareMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.SansSerif,
                )
                Text(
                    text = "Sankalpa",
                    color = ShareClay,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Serif,
                )
            }
        }
    }
}

@Composable
private fun CardShareBody(card: Card) {
    Text(
        text = card.kind.displayLabel().uppercase(),
        color = ShareMoss,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        fontFamily = FontFamily.SansSerif,
    )
    Spacer(Modifier.height(8.dp))
    if (!card.title.isNullOrBlank()) {
        Text(
            text = card.title,
            color = ShareBark,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
    }
    Text(
        text = parseRichText(card.body),
        color = ShareBark,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontFamily = FontFamily.Serif,
        maxLines = 9,
        overflow = TextOverflow.Ellipsis,
    )
}

private val shareCommittedKinds = listOf(CardKind.INTENTION, CardKind.TASK, CardKind.LEARNING)

@Composable
private fun ProgressShareBody(report: ProgressReport) {
    val percent = (report.completionRate * 100).roundToInt()
    Text(
        text = "Progress",
        color = ShareBark,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(4.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$percent%",
            color = ShareBark,
            fontSize = 32.sp,
            lineHeight = 36.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "${report.completed} of ${report.committed}\nfinished",
            color = ShareMuted,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontFamily = FontFamily.SansSerif,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    ShareRule(fraction = report.completionRate.toFloat(), height = 3.dp)
    Spacer(Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        ShareStat(value = report.completed.toString(), label = "Finished", modifier = Modifier.weight(1f))
        ShareStat(value = report.open.toString(), label = "Open", modifier = Modifier.weight(1f))
        ShareStat(value = report.completedLast7Days.toString(), label = "Last 7 days", modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    ShareSectionLabel("BY KIND")
    Spacer(Modifier.height(3.dp))
    val visibleKinds = shareCommittedKinds.mapNotNull { kind ->
        val progress = report.kindBreakdown[kind] ?: return@mapNotNull null
        if (progress.committed == 0) null else kind to progress
    }
    visibleKinds.forEach { (kind, progress) ->
        Column(modifier = Modifier.padding(bottom = 5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = kind.progressLabel(),
                    color = ShareBark,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontFamily = FontFamily.SansSerif,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${progress.completed} / ${progress.committed}",
                    color = ShareMuted,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontFamily = FontFamily.SansSerif,
                )
            }
            Spacer(Modifier.height(2.dp))
            ShareRule(fraction = progress.rate, height = 2.dp)
        }
    }
    Spacer(Modifier.height(2.dp))
    ShareSectionLabel("RECENTLY FINISHED")
    Spacer(Modifier.height(3.dp))
    if (report.recentCompleted.isEmpty()) {
        Text(
            text = "Nothing finished yet",
            color = ShareMuted,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontFamily = FontFamily.SansSerif,
        )
    } else {
        report.recentCompleted.take(2).forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "•",
                    color = ShareClay,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontFamily = FontFamily.SansSerif,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = parseRichText(item.label),
                    color = ShareBark,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ShareStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            color = ShareBark,
            fontSize = 15.sp,
            lineHeight = 18.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = label,
            color = ShareMuted,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontFamily = FontFamily.SansSerif,
        )
    }
}

@Composable
private fun ShareSectionLabel(text: String) {
    Text(
        text = text,
        color = ShareMoss,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.2.sp,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun ShareRule(fraction: Float, height: Dp) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(ShareClay.copy(alpha = 0.18f), RoundedCornerShape(height / 2)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .background(ShareMoss, RoundedCornerShape(height / 2)),
            )
        }
    }
}
