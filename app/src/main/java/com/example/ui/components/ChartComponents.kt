package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.DeliveryRecord
import com.example.engine.InningsState
import com.example.ui.theme.LocalBatTrackColors
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class RunRatePoint(
    val overNumber: Int,
    val runRate: Double,
    val cumulativeRuns: Int
)

fun computeRunRateSeries(innings: InningsState, ballsPerOver: Int): List<RunRatePoint> {
    if (innings.deliveries.isEmpty()) return emptyList()
    val byOver = innings.deliveries.groupBy { it.overNo }
    val maxOver = byOver.keys.maxOrNull() ?: return emptyList()
    val bpo = ballsPerOver.coerceAtLeast(1)
    var cumRuns = 0
    var cumLegalBalls = 0
    val points = mutableListOf<RunRatePoint>()
    for (ov in 0..maxOver) {
        val overDeliveries = byOver[ov].orEmpty()
        if (overDeliveries.isEmpty()) continue
        cumRuns += overDeliveries.sumOf { it.batRuns + it.extraRuns }
        cumLegalBalls += overDeliveries.count { it.isLegal }
        val crr = (cumRuns.toDouble() * bpo) / cumLegalBalls.coerceAtLeast(1)
        points += RunRatePoint(
            overNumber = ov + 1,
            runRate = crr,
            cumulativeRuns = cumRuns
        )
    }
    return points
}

@Composable
fun RunRateProgressionChart(
    inningsList: List<InningsState>,
    teamNames: List<String>,
    ballsPerOver: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = ext.boundaryAccent

    val inningsSeries = remember(inningsList, ballsPerOver) {
        inningsList.mapIndexedNotNull { idx, inn ->
            val pts = computeRunRateSeries(inn, ballsPerOver)
            if (pts.isEmpty()) null else Triple(idx, teamNames.getOrNull(idx) ?: "Innings ${inn.inningsNo}", pts)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("run_rate_progression_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (inningsSeries.isEmpty()) {
            Text(
                text = "No over progression data recorded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )
            return@Column
        }

        val modelProducer = remember { CartesianChartModelProducer() }
        LaunchedEffect(inningsSeries) {
            modelProducer.runTransaction {
                lineSeries {
                    inningsSeries.forEach { (_, _, pts) ->
                        series(
                            x = pts.map { it.overNumber },
                            y = pts.map { it.runRate }
                        )
                    }
                }
            }
        }

        val m3Theme = rememberM3VicoTheme()
        ProvideVicoTheme(m3Theme) {
            CartesianChartHost(
                chart = rememberCartesianChart(
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(fill(primary))
                            ),
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(fill(secondary))
                            )
                        )
                    ),
                    startAxis = VerticalAxis.rememberStart(),
                    bottomAxis = HorizontalAxis.rememberBottom()
                ),
                modelProducer = modelProducer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            inningsSeries.forEachIndexed { idx, (_, teamLabel, pts) ->
                val color = if (idx == 0) primary else secondary
                val finalRate = pts.last().runRate
                val peakRate = pts.maxOf { it.runRate }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = color, label = teamLabel)
                    Text(
                        text = String.format(
                            Locale.US,
                            "Final CRR %.2f • Peak %.2f (%d ov)",
                            finalRate,
                            peakRate,
                            pts.last().overNumber
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText
                    )
                }
            }
        }
    }
}

@Composable
fun ManhattanChart(
    innings: InningsState,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val primary = MaterialTheme.colorScheme.primary
    val wicketColor = ext.wicketDanger
    val outline = MaterialTheme.colorScheme.outline

    val byOver = innings.deliveries.groupBy { it.overNo }
    val maxOver = (byOver.keys.maxOrNull() ?: 0) + 1
    val overRuns = (0 until maxOver).map { ov ->
        val list = byOver[ov].orEmpty()
        val runs = list.sumOf { it.batRuns + it.extraRuns }
        val wickets = list.count { it.wicketType != null }
        runs to wickets
    }
    val maxRuns = (overRuns.maxOfOrNull { it.first } ?: 10).coerceAtLeast(6)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            val leftPad = 24f
            val bottomPad = 24f
            val chartW = size.width - leftPad - 12f
            val chartH = size.height - bottomPad - 16f

            // Baseline
            drawLine(
                color = outline,
                start = Offset(leftPad, chartH + 8f),
                end = Offset(size.width, chartH + 8f),
                strokeWidth = 2f
            )

            val slotW = chartW / overRuns.size.coerceAtLeast(1)
            val barW = (slotW * 0.62f).coerceAtMost(38f)

            overRuns.forEachIndexed { idx, (runs, wkts) ->
                val x = leftPad + idx * slotW + (slotW - barW) / 2f
                val h = (runs.toFloat() / maxRuns) * chartH
                val top = (chartH + 8f) - h
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(x, top),
                    size = Size(barW, h.coerceAtLeast(3f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                for (w in 0 until wkts) {
                    drawCircle(
                        color = wicketColor,
                        radius = 7f,
                        center = Offset(x + barW / 2f, (top - 12f - w * 16f).coerceAtLeast(8f))
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Over 1", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
            Text("Max $maxRuns runs/over • Red dots = wickets", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
            Text("Over $maxOver", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
        }
    }
}

@Composable
fun WormChart(
    inningsList: List<InningsState>,
    ballsPerOver: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = ext.boundaryAccent
    val outline = MaterialTheme.colorScheme.outline

    val series = inningsList.map { inn ->
        val byOver = inn.deliveries.groupBy { it.overNo }
        val maxOv = (byOver.keys.maxOrNull() ?: -1)
        (0..maxOv).map { ov ->
            byOver[ov]?.lastOrNull()?.scoreAfterRuns ?: 0
        }
    }
    val maxOvers = (series.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    val maxScore = (series.flatten().maxOrNull() ?: 20).coerceAtLeast(10)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            val pad = 16f
            val w = size.width - pad * 2
            val h = size.height - pad * 2

            drawLine(outline, Offset(pad, h + pad), Offset(w + pad, h + pad), 2f)
            drawLine(outline, Offset(pad, pad), Offset(pad, h + pad), 2f)

            series.forEachIndexed { idx, pts ->
                if (pts.isEmpty()) return@forEachIndexed
                val lineColor = if (idx == 0) primary else secondary
                val path = Path()
                path.moveTo(pad, h + pad)
                pts.forEachIndexed { ovIdx, score ->
                    val x = pad + ((ovIdx + 1).toFloat() / maxOvers) * w
                    val y = pad + h - (score.toFloat() / maxScore) * h
                    path.lineTo(x, y)
                    drawCircle(lineColor, radius = 5f, center = Offset(x, y))
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (inningsList.isNotEmpty()) {
                LegendDot(primary, "1st Innings")
            }
            if (inningsList.size > 1) {
                LegendDot(secondary, "2nd Innings")
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(10.dp)) {
            drawCircle(color = color)
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun WagonWheelChart(
    deliveries: List<DeliveryRecord>,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val primary = MaterialTheme.colorScheme.primary
    val boundary = ext.boundaryAccent

    val zoneRuns = IntArray(8)
    deliveries.forEach { d ->
        val z = d.shotZone ?: return@forEach
        if (z in 1..8) zoneRuns[z - 1] += d.batRuns
    }
    val maxZone = zoneRuns.maxOrNull()?.coerceAtLeast(1) ?: 1

    val zoneNames = listOf("Straight", "Long Off", "Cover", "Point", "3rd Man", "Fine Leg", "Square", "Midwicket")

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .padding(8.dp)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            // Pitch turf circles
            drawCircle(color = primary.copy(alpha = 0.12f), radius = radius, center = center)
            drawCircle(color = primary.copy(alpha = 0.25f), radius = radius, center = center, style = Stroke(2f))
            drawCircle(color = primary.copy(alpha = 0.18f), radius = radius * 0.55f, center = center, style = Stroke(1.5f))

            for (i in 0 until 8) {
                val angleRad = (-90.0 + i * 45.0) * PI / 180.0
                val runs = zoneRuns[i]
                val ratio = runs.toFloat() / maxZone
                val endX = center.x + (radius * (0.25f + 0.72f * ratio) * cos(angleRad)).toFloat()
                val endY = center.y + (radius * (0.25f + 0.72f * ratio) * sin(angleRad)).toFloat()
                if (runs > 0) {
                    drawLine(
                        color = if (runs >= maxZone * 0.7f) boundary else primary,
                        start = center,
                        end = Offset(endX, endY),
                        strokeWidth = 6f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = if (runs >= maxZone * 0.7f) boundary else primary,
                        radius = 6f,
                        center = Offset(endX, endY)
                    )
                } else {
                    val guideX = center.x + (radius * cos(angleRad)).toFloat()
                    val guideY = center.y + (radius * sin(angleRad)).toFloat()
                    drawLine(
                        color = primary.copy(alpha = 0.14f),
                        start = center,
                        end = Offset(guideX, guideY),
                        strokeWidth = 1.5f
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            zoneNames.forEachIndexed { idx, name ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(name, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    Text("${zoneRuns[idx]} r", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun ScoringZoneSelector(
    selectedZone: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val zones = listOf(
        1 to "Straight",
        2 to "Long Off",
        3 to "Cover",
        4 to "Point",
        5 to "3rd Man",
        6 to "Fine Leg",
        7 to "Square",
        8 to "Midwicket"
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        zones.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { (id, label) ->
                    val selected = selectedZone == id
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelect(id) },
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
