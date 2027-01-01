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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.model.IntentionBucket
import com.samratvsn.sankalpa.domain.model.ProgressReport
import com.samratvsn.sankalpa.ui.components.label
import com.samratvsn.sankalpa.ui.theme.ShareBark
import com.samratvsn.sankalpa.ui.theme.ShareClay
import com.samratvsn.sankalpa.ui.theme.ShareMoss
import com.samratvsn.sankalpa.ui.theme.ShareMuted
import com.samratvsn.sankalpa.ui.theme.ShareParchment
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
                    ShareCardContent(target)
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
                                val image = graphicsLayer.toImageBitmap()
                                val result = ShareCardExporter.share(context, image, fileNamePrefix)
                                if (result.isFailure) failed = true
                                exporting = false
                            }
                        },
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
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

private val shareDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())

private fun formatShareDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate().format(shareDateFormatter)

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
        text = card.kind.label().uppercase(Locale.getDefault()),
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
        text = card.body,
        color = ShareBark,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontFamily = FontFamily.Serif,
        maxLines = 9,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ProgressShareBody(report: ProgressReport) {
    Text(
        text = "PROGRESS REPORT",
        color = ShareMoss,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        fontFamily = FontFamily.SansSerif,
    )
    Spacer(Modifier.height(8.dp))
    val percent = (report.completionRate * 100).toInt()
    Text(
        text = "$percent%",
        color = ShareBark,
        fontSize = 44.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = "completion",
        color = ShareMuted,
        fontSize = 12.sp,
        fontFamily = FontFamily.SansSerif,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "${report.completed} of ${report.committed} committed completed",
        color = ShareBark,
        fontSize = 14.sp,
        fontFamily = FontFamily.SansSerif,
    )
    Spacer(Modifier.height(14.dp))
    val maxCount = (report.bucketCounts.values.maxOrNull() ?: 0).coerceAtLeast(1)
    IntentionBucket.entries.forEach { bucket ->
        val count = report.bucketCounts[bucket] ?: 0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = bucket.label(),
                color = ShareMuted,
                fontSize = 11.sp,
                fontFamily = FontFamily.SansSerif,
                modifier = Modifier.width(72.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .background(ShareClay.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(count.toFloat() / maxCount.toFloat())
                        .height(8.dp)
                        .background(ShareClay, RoundedCornerShape(4.dp)),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = count.toString(),
                color = ShareBark,
                fontSize = 11.sp,
                fontFamily = FontFamily.SansSerif,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Completed in the last 7 days: ${report.completedLast7Days}",
        color = ShareBark,
        fontSize = 12.sp,
        fontFamily = FontFamily.SansSerif,
    )
}
