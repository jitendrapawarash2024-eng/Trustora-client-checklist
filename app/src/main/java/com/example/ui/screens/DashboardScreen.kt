package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AgencySettings
import com.example.data.model.DashboardStats
import com.example.data.model.OrderStatus
import com.example.data.model.PeriodReport
import com.example.data.model.ReportPeriod
import com.example.data.util.DateUtils
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTrustoraColors
import com.example.ui.theme.TrustoraNavy
import com.example.ui.theme.TrustoraNavyDark
import com.example.ui.theme.TrustoraNavyLight
import java.util.Locale

@Composable
fun DashboardScreen(
    settings: AgencySettings,
    stats: DashboardStats,
    dailyReport: PeriodReport,
    weeklyReport: PeriodReport,
    monthlyReport: PeriodReport,
    onOpenOrderStatus: (OrderStatus) -> Unit,
    onCreateOrder: () -> Unit,
    onOpenStaff: () -> Unit,
    onAddStaff: () -> Unit,
    onOpenClients: () -> Unit,
    onAddClient: () -> Unit,
    onOpenReports: (ReportPeriod) -> Unit,
    onOpenBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTrustoraColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Executive Hero Header Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(TrustoraNavyDark, TrustoraNavy, TrustoraNavyLight)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.agencyName,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    letterSpacing = 0.8.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Service Agency Management",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD6EA)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = "Offline Mode",
                                    tint = Color(0xFF90CAF9),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Offline",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "TOTAL ORDERS",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                color = Color(0xFFAFC0DC)
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = stats.totalOrders.toString(),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontSize = 34.sp
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.testTag("kpi_total_orders")
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = String.format(Locale.US, "%.0f%% done", stats.completionPercent),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF81C784),
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        Button(
                            onClick = onCreateOrder,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = TrustoraNavy
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("dashboard_new_order_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Order", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (stats.totalOrders > 0) {
                        // Mini color-coded order status distribution bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            val t = stats.totalOrders.toFloat()
                            if (stats.activeOrders > 0) {
                                Box(Modifier.weight(stats.activeOrders / t).height(6.dp).background(Color(0xFF64B5F6)))
                            }
                            if (stats.completedOrders > 0) {
                                Box(Modifier.weight(stats.completedOrders / t).height(6.dp).background(Color(0xFF66BB6A)))
                            }
                            if (stats.cancelledOrders > 0) {
                                Box(Modifier.weight(stats.cancelledOrders / t).height(6.dp).background(Color(0xFFEF5350)))
                            }
                            if (stats.uncompletedOrders > 0) {
                                Box(Modifier.weight(stats.uncompletedOrders / t).height(6.dp).background(Color(0xFFB71C1C)))
                            }
                        }
                    }
                }
            }
        }

        // Expiring Soon Alert
        if (stats.expiringSoonCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenOrderStatus(OrderStatus.NOW) },
                    shape = RoundedCornerShape(16.dp),
                    color = semantic.warning.container,
                    border = BorderStroke(1.dp, semantic.warning.color.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Expiring Soon",
                            tint = semantic.warning.color,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stats.expiringSoonCount} active order${if (stats.expiringSoonCount == 1) "" else "s"} expiring within 24h",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.warning.onContainer
                            )
                            Text(
                                text = "Tap to review, complete, or prepare extensions",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warning.onContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = semantic.warning.color
                        )
                    }
                }
            }
        }

        // Order Status KPI Grid (4 Distinct Colors)
        item {
            SectionHeader(title = "Order Status Overview")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Active Orders (NOW)",
                        value = stats.activeOrders.toString(),
                        icon = Icons.Outlined.PlayCircleOutline,
                        accent = semantic.now.color,
                        containerBg = semantic.now.container,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_active_orders"),
                        onClick = { onOpenOrderStatus(OrderStatus.NOW) }
                    )
                    KpiCard(
                        title = "Completed Orders",
                        value = stats.completedOrders.toString(),
                        icon = Icons.Outlined.CheckCircle,
                        accent = semantic.complete.color,
                        containerBg = semantic.complete.container,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_completed_orders"),
                        onClick = { onOpenOrderStatus(OrderStatus.COMPLETE) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Cancelled Orders",
                        value = stats.cancelledOrders.toString(),
                        icon = Icons.Outlined.Cancel,
                        accent = semantic.cancelled.color,
                        containerBg = semantic.cancelled.container,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_cancelled_orders"),
                        onClick = { onOpenOrderStatus(OrderStatus.CANCELLED) }
                    )
                    KpiCard(
                        title = "Uncompleted Orders",
                        value = stats.uncompletedOrders.toString(),
                        icon = Icons.Outlined.ErrorOutline,
                        accent = semantic.uncomplete.color,
                        containerBg = semantic.uncomplete.container,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_uncompleted_orders"),
                        onClick = { onOpenOrderStatus(OrderStatus.UNCOMPLETE) }
                    )
                }
            }
        }

        // Workforce & Clients KPIs
        item {
            SectionHeader(title = "Workforce & Clients")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Total Employees",
                        value = stats.totalEmployees.toString(),
                        icon = Icons.Outlined.Groups,
                        accent = MaterialTheme.colorScheme.primary,
                        containerBg = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_total_employees"),
                        onClick = onOpenStaff
                    )
                    KpiCard(
                        title = "Available Employees",
                        value = stats.availableEmployees.toString(),
                        icon = Icons.Outlined.Badge,
                        accent = semantic.complete.color,
                        containerBg = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_available_employees"),
                        onClick = onOpenStaff
                    )
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenClients),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Business,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Registered Clients / Hotels",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${stats.totalClients} Client${if (stats.totalClients == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Open clients",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Daily / Weekly / Monthly Reports
        item {
            SectionHeader(
                title = "Period Reports",
                trailingText = "All Reports",
                onTrailingClick = { onOpenReports(ReportPeriod.MONTHLY) }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PeriodSummaryCard(
                    label = "Daily Report",
                    subtitle = DateUtils.formatDate(System.currentTimeMillis()),
                    report = dailyReport,
                    onClick = { onOpenReports(ReportPeriod.DAILY) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PeriodMiniCard(
                        label = "Weekly",
                        report = weeklyReport,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenReports(ReportPeriod.WEEKLY) }
                    )
                    PeriodMiniCard(
                        label = "Monthly",
                        report = monthlyReport,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenReports(ReportPeriod.MONTHLY) }
                    )
                }
            }
        }

        // Quick Actions
        item {
            SectionHeader(title = "Quick Actions")
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "Add Staff",
                    icon = Icons.Outlined.PersonAdd,
                    accent = semantic.now.color,
                    modifier = Modifier.weight(1f),
                    onClick = onAddStaff
                )
                QuickActionTile(
                    title = "Add Client",
                    icon = Icons.Outlined.Business,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onAddClient
                )
                QuickActionTile(
                    title = "Backup ZIP",
                    icon = Icons.Outlined.FolderZip,
                    accent = semantic.complete.color,
                    modifier = Modifier.weight(1f).testTag("dashboard_backup_action"),
                    onClick = onOpenBackup
                )
            }
        }

        // Last Backup Status Strip
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenBackup),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.border)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = if (settings.lastBackupAt != null) semantic.complete.color else semantic.warning.color,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.lastBackupAt != null) {
                                "Last Backup: ${DateUtils.formatDateTime(settings.lastBackupAt)}"
                            } else {
                                "No ZIP backup created yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap to export ZIP + JSON, Excel, PDF, or share on WhatsApp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "Open backup",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    containerBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = containerBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PeriodSummaryCard(
    label: String,
    subtitle: String,
    report: PeriodReport,
    onClick: () -> Unit
) {
    val semantic = LocalTrustoraColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = semantic.complete.container
                ) {
                    Text(
                        text = String.format(Locale.US, "%.0f%% Done", report.completionPercent),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = semantic.complete.color,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (report.completionPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = semantic.complete.color,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniStat("Total", report.totalOrders, MaterialTheme.colorScheme.onSurface)
                MiniStat("NOW", report.nowCount, semantic.now.color)
                MiniStat("Done", report.completedCount, semantic.complete.color)
                MiniStat("Canc.", report.cancelledCount, semantic.cancelled.color)
                MiniStat("Uncmp.", report.uncompletedCount, semantic.uncomplete.color)
            }
        }
    }
}

@Composable
private fun PeriodMiniCard(
    label: String,
    report: PeriodReport,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTrustoraColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Icon(
                    imageVector = Icons.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "${report.totalOrders} orders",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = String.format(
                    Locale.US,
                    "%d done • %.0f%%",
                    report.completedCount,
                    report.completionPercent
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalTrustoraColors.current.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
