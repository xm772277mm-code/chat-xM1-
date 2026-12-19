package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.EntryStatus
import com.example.data.VerificationStatus
import com.example.ui.theme.MetricLargeStyle
import com.example.ui.theme.MetricStyle
import com.google.firebase.auth.FirebaseUser
import java.util.Locale

@Composable
fun TelemetryScreen(
    viewModel: MadarViewModel,
    currentUser: FirebaseUser?,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val sessionHistory by viewModel.sessionMetricsHistory.collectAsStateWithLifecycle()
    val approvedState by viewModel.approvedEntriesState.collectAsStateWithLifecycle()
    val myEntriesState by viewModel.myEntriesState.collectAsStateWithLifecycle()

    val modelMessages = remember(messagesState) {
        (messagesState as? DataUiState.Success)?.data
            ?.filter { it.role == "model" && it.durationMs > 0L }
            .orEmpty()
    }
    val metricSamples = remember(sessionHistory, modelMessages) {
        if (sessionHistory.isNotEmpty()) {
            sessionHistory
        } else {
            modelMessages.map {
                com.example.data.StreamMetrics(
                    modelUsed = it.modelUsed,
                    ttftMs = it.ttftMs,
                    durationMs = it.durationMs,
                    outputTokens = it.outputTokens,
                    promptTokens = it.promptTokens,
                    tokensPerSecond = it.tokensPerSecond,
                    exactTokenCount = it.exactTokenCount
                )
            }
        }
    }
    val approvedCount = (approvedState as? DataUiState.Success)?.data?.size ?: 0
    val myEntries = (myEntriesState as? DataUiState.Success)?.data.orEmpty()
    val pendingCount = myEntries.count { it.parsedStatus == EntryStatus.PENDING }
    val rejectedCount = myEntries.count { it.parsedStatus == EntryStatus.REJECTED }
    val verifiedCount = myEntries.count { it.parsedVerification == VerificationStatus.VERIFIED }

    val avgSpeed = remember(metricSamples) {
        if (metricSamples.isEmpty()) 0.0 else metricSamples.map { it.tokensPerSecond }.average()
    }
    val avgTtft = remember(metricSamples) {
        if (metricSamples.isEmpty()) 0L else metricSamples.map { it.ttftMs }.average().toLong()
    }
    val totalTokens = remember(metricSamples) { metricSamples.sumOf { it.outputTokens } }
    val hasApproxTokens = remember(metricSamples) { metricSamples.any { !it.exactTokenCount } }
    val webGroundedCount = remember(modelMessages) { modelMessages.count { it.usedWebSearch } }
    val speedSeries = remember(metricSamples) { metricSamples.takeLast(14).map { it.tokensPerSecond.toFloat() } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                text = stringResource(R.string.tel_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.tel_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 2x2 Real Metrics Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                title = stringResource(R.string.tel_avg_speed),
                value = if (metricSamples.isEmpty()) "—" else String.format(Locale.US, "%.1f", avgSpeed),
                unit = "tok/s",
                icon = Icons.Rounded.Speed,
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = stringResource(R.string.tel_avg_ttft),
                value = if (metricSamples.isEmpty()) "—" else "$avgTtft",
                unit = "ms",
                icon = Icons.Rounded.Timer,
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                title = stringResource(R.string.tel_total_tokens),
                value = if (metricSamples.isEmpty()) "0" else "${if (hasApproxTokens) "~" else ""}$totalTokens",
                unit = "tokens",
                icon = Icons.Rounded.Token,
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = stringResource(R.string.tel_web_grounded),
                value = "$webGroundedCount",
                unit = "/ ${maxOf(modelMessages.size, metricSamples.size)}",
                icon = Icons.Rounded.Language,
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }

        // Live Throughput Sparkline Chart
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tel_chart_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (speedSeries.isNotEmpty()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            val peak = speedSeries.maxOrNull() ?: 0f
                            Text(
                                text = "Peak ${String.format(Locale.US, "%.1f", peak)}",
                                style = MetricStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (speedSeries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.tel_chart_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    ThroughputChart(
                        values = speedSeries,
                        lineColor = MaterialTheme.colorScheme.primary,
                        dotInnerColor = MaterialTheme.colorScheme.background,
                        gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                    )
                }
            }
        }

        // Knowledge base status breakdown
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            val totalKb = maxOf(1, approvedCount + pendingCount + rejectedCount)
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tel_kb_stats_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatProgressRow("معارف معتمدة تغذي المحادثة", approvedCount, totalKb, MaterialTheme.colorScheme.secondary)
                StatProgressRow("مساهمات قيد المراجعة", pendingCount, totalKb, MaterialTheme.colorScheme.tertiary)
                StatProgressRow("مساهمات موثوقة آليًا (من مدخلاتك)", verifiedCount, maxOf(1, myEntries.size), MaterialTheme.colorScheme.primary)
                StatProgressRow("مدخلات مرفوضة", rejectedCount, totalKb, MaterialTheme.colorScheme.error)
            }
        }

        // Real Engine Transparency Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tel_transparency_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.tel_transparency_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Connected Google Account + Sign Out
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = currentUser?.displayName?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.tel_account_section),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        currentUser?.email?.let { email ->
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = email,
                                    style = MetricStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onSignOutClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.sign_out),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    unit: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = value,
                        style = MetricLargeStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = unit,
                        style = MetricStyle,
                        color = accent.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThroughputChart(
    values: List<Float>,
    lineColor: Color,
    dotInnerColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padTop = 10.dp.toPx()
        val padBottom = 10.dp.toPx()
        val chartH = h - padTop - padBottom

        // Horizontal guide lines
        for (i in 0..3) {
            val y = padTop + (chartH * i / 3f)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val maxVal = maxOf(10f, (values.maxOrNull() ?: 10f) * 1.15f)
        val stepX = if (values.size <= 1) 0f else w / (values.size - 1)

        val points = values.mapIndexed { idx, v ->
            val x = if (values.size == 1) w / 2f else idx * stepX
            val y = padTop + chartH - (v / maxVal).coerceIn(0f, 1f) * chartH
            Offset(x, y)
        }

        if (points.size >= 2) {
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, padTop + chartH)
                lineTo(points.first().x, padTop + chartH)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.16f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + chartH
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        points.forEach { pt ->
            drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = pt)
            drawCircle(color = dotInnerColor, radius = 1.75.dp.toPx(), center = pt)
        }
    }
}

@Composable
private fun StatProgressRow(
    label: String,
    count: Int,
    total: Int,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$count",
                style = MetricStyle.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { (count.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}
