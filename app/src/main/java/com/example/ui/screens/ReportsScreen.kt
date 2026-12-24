package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PeriodReport
import com.example.data.model.ReportPeriod
import com.example.data.util.DateUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonoIdBadge
import com.example.ui.components.RatingPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTrustoraColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    initialPeriod: ReportPeriod,
    computeReport: (ReportPeriod, Long?, Long?) -> PeriodReport,
    onExportPdf: (PeriodReport, Boolean) -> Unit,
    onExportXlsx: (PeriodReport, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember(initialPeriod) { mutableStateOf(initialPeriod) }
    var customStartMillis by remember { mutableLongStateOf(DateUtils.startOfMonth()) }
    var customEndMillis by remember { mutableLongStateOf(DateUtils.endOfDay()) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    val report = remember(selectedPeriod, customStartMillis, customEndMillis, computeReport) {
        computeReport(
            selectedPeriod,
            if (selectedPeriod == ReportPeriod.CUSTOM) customStartMillis else null,
            if (selectedPeriod == ReportPeriod.CUSTOM) customEndMillis else null
        )
    }
    val semantic = LocalTrustoraColors.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Reports & Analytics", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding())
                .testTag("reports_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Period Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = selectedPeriod == p,
                            onClick = { selectedPeriod = p },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("report_period_${p.name.lowercase()}")
                        )
                    }
                }
            }

            if (selectedPeriod == ReportPeriod.CUSTOM) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickStart = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("From: ${DateUtils.formatDate(customStartMillis)}")
                        }
                        OutlinedButton(
                            onClick = { pickEnd = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("To: ${DateUtils.formatDate(customEndMillis)}")
                        }
                    }
                }
            }

            // Export Actions Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(report.title, style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onExportPdf(report, false) },
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.cancelled.color),
                                modifier = Modifier.weight(1f).testTag("report_export_pdf_btn"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF")
                            }
                            IconButton(onClick = { onExportPdf(report, true) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share PDF report")
                            }
                            Button(
                                onClick = { onExportXlsx(report, false) },
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.complete.color),
                                modifier = Modifier.weight(1f).testTag("report_export_xlsx_btn"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Excel")
                            }
                            IconButton(onClick = { onExportXlsx(report, true) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share Excel report")
                            }
                        }
                    }
                }
            }

            // Donut Chart & Completion Rate
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Order Status Statistics", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            StatusDonutChart(
                                report = report,
                                modifier = Modifier.size(124.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LegendRow("NOW (Active)", report.nowCount, semantic.now.color)
                                LegendRow("COMPLETE", report.completedCount, semantic.complete.color)
                                LegendRow("CANCELLED", report.cancelledCount, semantic.cancelled.color)
                                LegendRow("UNCOMPLETE", report.uncompletedCount, semantic.uncomplete.color)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Completion (All Orders)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = String.format(Locale.US, "%.1f%%", report.completionPercent),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                    color = semantic.complete.color
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Completion (Finalized)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = String.format(Locale.US, "%.1f%%", report.finalizedCompletionPercent),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (report.totalOrders == 0) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Assessment,
                        title = "No orders in this period",
                        message = "Try switching to Monthly, All Time, or creating new orders to populate reports."
                    )
                }
            } else {
                // Client-wise History
                item {
                    Text(
                        text = "Client-wise Order History (${report.clientRows.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            report.clientRows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            MonoIdBadge(id = row.clientId)
                                            Text(row.clientName, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text(
                                            "${row.totalOrders} ord",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        MiniBadgeCount("NOW", row.nowCount, semantic.now.color)
                                        MiniBadgeCount("Done", row.completedCount, semantic.complete.color)
                                        MiniBadgeCount("Canc.", row.cancelledCount, semantic.cancelled.color)
                                        MiniBadgeCount("Uncmp.", row.uncompletedCount, semantic.uncomplete.color)
                                    }
                                }
                            }
                        }
                    }
                }

                // Employee-wise History
                if (report.employeeRows.isNotEmpty()) {
                    item {
                        Text(
                            text = "Employee-wise Assignment History (${report.employeeRows.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                report.employeeRows.forEachIndexed { idx, row ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                MonoIdBadge(id = row.employeeId)
                                                Text(row.employeeName, style = MaterialTheme.typography.titleSmall)
                                            }
                                            RatingPill(rating = row.rating)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                MiniBadgeCount("NOW", row.nowCount, semantic.now.color)
                                                MiniBadgeCount("Done", row.completedCount, semantic.complete.color)
                                                MiniBadgeCount("Canc.", row.cancelledCount, semantic.cancelled.color)
                                                MiniBadgeCount("Uncmp.", row.uncompletedCount, semantic.uncomplete.color)
                                            }
                                            Text(
                                                "Total: ${row.totalAssignments}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.localMillisToUtcPickerDate(customStartMillis))
        DatePickerDialog(
            onDismissRequest = { pickStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        customStartMillis = DateUtils.startOfDay(DateUtils.combineDateAndTime(it, 0, 0))
                    }
                    pickStart = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickStart = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (pickEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.localMillisToUtcPickerDate(customEndMillis))
        DatePickerDialog(
            onDismissRequest = { pickEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        customEndMillis = DateUtils.endOfDay(DateUtils.combineDateAndTime(it, 23, 59))
                    }
                    pickEnd = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickEnd = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun StatusDonutChart(
    report: PeriodReport,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTrustoraColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val segments = listOf(
        report.nowCount.toFloat() to semantic.now.color,
        report.completedCount.toFloat() to semantic.complete.color,
        report.cancelledCount.toFloat() to semantic.cancelled.color,
        report.uncompletedCount.toFloat() to semantic.uncomplete.color
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 18.dp.toPx()
            val inset = strokeW / 2f
            val arcSize = Size(size.width - strokeW, size.height - strokeW)
            val topLeft = Offset(inset, inset)

            if (report.totalOrders <= 0) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW)
                )
            } else {
                var startAngle = -90f
                val total = report.totalOrders.toFloat()
                segments.forEach { (value, color) ->
                    if (value > 0f) {
                        val sweep = (value / total) * 360f
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = report.totalOrders.toString(),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "ORDERS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendRow(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
    }
}

@Composable
private fun MiniBadgeCount(label: String, count: Int, color: Color) {
    Text(
        text = "$label: $count",
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.SemiBold
        ),
        color = color
    )
}
