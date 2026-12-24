package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.model.AgencySettings
import com.example.data.model.ExportedFileInfo
import com.example.data.model.PeriodReport
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import java.io.File
import java.util.Locale

/**
 * Offline native Android PdfDocument generator producing executive multi-page A4 reports.
 */
object PdfReportExporter {
    const val MIME_PDF = "application/pdf"
    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val COLOR_NAVY = Color.parseColor("#162E52")
    private val COLOR_BLUE = Color.parseColor("#1565C0")
    private val COLOR_GREEN = Color.parseColor("#2E7D32")
    private val COLOR_RED = Color.parseColor("#C62828")
    private val COLOR_DARK_RED = Color.parseColor("#7F0000")
    private val COLOR_TEXT = Color.parseColor("#1A2233")
    private val COLOR_MUTED = Color.parseColor("#5C6B82")
    private val COLOR_SURFACE = Color.parseColor("#F4F6FA")
    private val COLOR_BORDER = Color.parseColor("#D6DCE8")

    fun exportReportPdf(
        context: Context,
        report: PeriodReport,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        settings: AgencySettings,
        includeDirectory: Boolean = false
    ): ExportedFileInfo {
        val slug = report.period.name.lowercase(Locale.US)
        val fileName = if (includeDirectory) {
            "TRUSTORA_Complete_Business_Records_${DateUtils.formatFileTimestamp()}.pdf"
        } else {
            "TRUSTORA_Report_${slug}_${DateUtils.formatFileTimestamp()}.pdf"
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)

        val nativeOk = runCatching {
            val pdf = PdfDocument()
            try {
                val state = PageState(pdf, settings.agencyName, report.title)
                state.startNewPage(firstPage = true)
                renderNativeContent(state, report, employees, clients, includeDirectory)
                state.finishCurrentPage()
                file.outputStream().use { pdf.writeTo(it) }
            } finally {
                runCatching { pdf.close() }
            }
        }.isSuccess

        if (!nativeOk) {
            writeFallbackPdf14(file, report, employees, clients, settings, includeDirectory)
        }

        return ExportedFileInfo(
            fileName = fileName,
            displayPath = "PDF Report (.pdf)",
            sizeBytes = file.length(),
            mimeType = MIME_PDF,
            createdAtMillis = System.currentTimeMillis(),
            cacheFilePath = file.absolutePath
        )
    }

    private fun renderNativeContent(
        state: PageState,
        report: PeriodReport,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        includeDirectory: Boolean
    ) {

        // KPI Summary Cards
        state.drawKpiGrid(report)

        // Status Distribution Bar
        state.drawStatusBar(report)

        // Client-wise Summary
        if (report.clientRows.isNotEmpty()) {
            state.drawSectionHeader("Client-wise Order History (${report.clientRows.size})")
            state.drawTable(
                headers = listOf("Client", "Type", "Total", "NOW", "Done", "Canc.", "Uncmp."),
                widths = floatArrayOf(0.30f, 0.16f, 0.11f, 0.10f, 0.11f, 0.11f, 0.11f),
                rows = report.clientRows.map {
                    listOf(
                        truncate(it.clientName, 26),
                        truncate(it.clientType, 12),
                        it.totalOrders.toString(),
                        it.nowCount.toString(),
                        it.completedCount.toString(),
                        it.cancelledCount.toString(),
                        it.uncompletedCount.toString()
                    )
                }
            )
        }

        // Employee-wise Summary
        if (report.employeeRows.isNotEmpty()) {
            state.drawSectionHeader("Employee-wise Assignment History (${report.employeeRows.size})")
            state.drawTable(
                headers = listOf("ID", "Employee", "Rating", "Total", "NOW", "Done", "Uncmp."),
                widths = floatArrayOf(0.14f, 0.28f, 0.14f, 0.11f, 0.11f, 0.11f, 0.11f),
                rows = report.employeeRows.map {
                    listOf(
                        it.employeeId,
                        truncate(it.employeeName, 24),
                        it.rating.label,
                        it.totalAssignments.toString(),
                        it.nowCount.toString(),
                        it.completedCount.toString(),
                        it.uncompletedCount.toString()
                    )
                }
            )
        }

        // Order Records Table
        state.drawSectionHeader("Orders Breakdown (${report.filteredOrders.size})")
        if (report.filteredOrders.isEmpty()) {
            state.drawBodyText("No orders found in this selected period.")
        } else {
            val empMap = employees.associateBy { it.employeeId }
            state.drawTable(
                headers = listOf("Order ID", "Status", "Client", "Staff", "Start", "Days", "Expiry"),
                widths = floatArrayOf(0.13f, 0.13f, 0.22f, 0.14f, 0.14f, 0.08f, 0.16f),
                rows = report.filteredOrders.map { o ->
                    val staffCount = ListJsonCodec.decode(o.assignedEmployeeIdsJson).size
                    val staffLabel = "$staffCount/${o.requiredQuantity}"
                    listOf(
                        o.orderId,
                        o.status,
                        truncate(o.clientNameSnapshot, 18),
                        staffLabel,
                        DateUtils.formatDate(o.startTimeMillis),
                        "${o.durationDays}d",
                        DateUtils.formatDate(o.expiryTimeMillis)
                    )
                }
            )
            // Cancellation notes if any
            val cancelled = report.filteredOrders.filter { !it.cancellationReason.isNullOrBlank() }
            if (cancelled.isNotEmpty()) {
                state.drawSectionHeader("Cancellation Reasons")
                cancelled.forEach { o ->
                    state.drawBodyText("${o.orderId} (${o.clientNameSnapshot}): ${o.cancellationReason}")
                }
            }
            // Also list assigned staff IDs concisely if directory included
            if (includeDirectory) {
                state.drawSectionHeader("Employees Directory (${employees.size})")
                if (employees.isEmpty()) {
                    state.drawBodyText("No employees registered.")
                } else {
                    state.drawTable(
                        headers = listOf("ID", "Name", "Age/Gen", "Mobile", "Rating", "Status"),
                        widths = floatArrayOf(0.14f, 0.26f, 0.14f, 0.18f, 0.12f, 0.16f),
                        rows = employees.map { e ->
                            listOf(
                                e.employeeId,
                                truncate(e.name, 22),
                                "${e.age} / ${e.gender.take(1)}",
                                truncate(e.mobile, 14),
                                e.ratingEnum().label,
                                if (e.isAvailable) "Available" else "Unavailable"
                            )
                        }
                    )
                }
                state.drawSectionHeader("Clients Directory (${clients.size})")
                if (clients.isEmpty()) {
                    state.drawBodyText("No clients registered.")
                } else {
                    state.drawTable(
                        headers = listOf("ID", "Client / Hotel", "Type", "Contact", "Mobile"),
                        widths = floatArrayOf(0.14f, 0.29f, 0.17f, 0.22f, 0.18f),
                        rows = clients.map { c ->
                            listOf(
                                c.clientId,
                                truncate(c.name, 24),
                                truncate(c.clientType, 12),
                                truncate(c.contactPerson, 18),
                                truncate(c.mobile, 14)
                            )
                        }
                    )
                }
                // Unused lookup check avoided
                empMap.size
            }
        }

    }

    private fun writeFallbackPdf14(
        file: File,
        report: PeriodReport,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        settings: AgencySettings,
        includeDirectory: Boolean
    ) {
        val lines = mutableListOf<String>()
        lines.add("${settings.agencyName} - ${report.title}")
        lines.add("Generated: ${DateUtils.formatDateTime(System.currentTimeMillis())} | Offline Record")
        lines.add("----------------------------------------------------------------------")
        lines.add(
            "TOTAL: ${report.totalOrders} | NOW: ${report.nowCount} | COMPLETE: ${report.completedCount} | " +
                "CANCELLED: ${report.cancelledCount} | UNCOMPLETE: ${report.uncompletedCount}"
        )
        lines.add(
            String.format(
                Locale.US,
                "Completion (All): %.1f%% | Completion (Finalized): %.1f%%",
                report.completionPercent,
                report.finalizedCompletionPercent
            )
        )
        lines.add("")
        lines.add("ORDERS (${report.filteredOrders.size}):")
        report.filteredOrders.forEach { o ->
            lines.add(
                "${o.orderId} [${o.status}] ${truncate(o.clientNameSnapshot, 28)} | " +
                    "${o.durationDays}d | Exp: ${DateUtils.formatDate(o.expiryTimeMillis)}"
            )
        }
        if (includeDirectory) {
            lines.add("")
            lines.add("EMPLOYEES (${employees.size}):")
            employees.forEach { e ->
                lines.add("${e.employeeId} | ${e.name} | ${e.ratingEnum().label} | ${if (e.isAvailable) "Available" else "Unavailable"}")
            }
            lines.add("")
            lines.add("CLIENTS (${clients.size}):")
            clients.forEach { c ->
                lines.add("${c.clientId} | ${c.name} (${c.clientType}) | ${c.contactPerson} ${c.mobile}")
            }
        }

        val linesPerPage = 48
        val pageChunks = lines.chunked(linesPerPage).ifEmpty { listOf(listOf(settings.agencyName)) }
        val objects = mutableListOf<String>()
        // 1: Catalog, 2: Pages, 3: Font
        val pageObjIds = mutableListOf<Int>()
        objects.add("") // placeholder 1
        objects.add("") // placeholder 2
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>") // 3

        pageChunks.forEachIndexed { idx, chunk ->
            val contentStream = buildString {
                append("BT\n/F1 10 Tf\n36 800 Td\n14 TL\n")
                chunk.forEach { line ->
                    val safe = line
                        .replace("\\", "\\\\")
                        .replace("(", "\\(")
                        .replace(")", "\\)")
                        .replace(Regex("[^\\x20-\\x7E]"), " ")
                    append("($safe) Tj T*\n")
                }
                append("ET\n")
            }
            val streamBytes = contentStream.toByteArray(Charsets.US_ASCII)
            val contentObjId = objects.size + 1
            objects.add("<< /Length ${streamBytes.size} >>\nstream\n$contentStream\nendstream")
            val pageObjId = objects.size + 1
            pageObjIds.add(pageObjId)
            objects.add(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] " +
                    "/Resources << /Font << /F1 3 0 R >> >> /Contents $contentObjId 0 R >>"
            )
            // Keep page counter note harmless
            if (idx < 0) pageObjIds.clear()
        }

        objects[0] = "<< /Type /Catalog /Pages 2 0 R >>"
        objects[1] = "<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count ${pageObjIds.size} >>"

        val out = StringBuilder()
        out.append("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        offsets.add(0)
        objects.forEachIndexed { i, body ->
            offsets.add(out.length)
            out.append("${i + 1} 0 obj\n$body\nendobj\n")
        }
        val xrefPos = out.length
        out.append("xref\n0 ${objects.size + 1}\n")
        out.append("0000000000 65535 f \n")
        for (i in 1..objects.size) {
            out.append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
        }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        file.writeText(out.toString(), Charsets.US_ASCII)
    }

    private fun truncate(text: String, max: Int): String {
        val clean = text.replace("\n", " ").trim()
        return if (clean.length <= max) clean else clean.take(max - 1) + "…"
    }

    private class PageState(
        private val pdf: PdfDocument,
        private val agencyName: String,
        private val reportTitle: String
    ) {
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var pageNumber = 0
        private var y = MARGIN

        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD6EA")
            textSize = 10f
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT
            textSize = 8.5f
        }
        private val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 7.8f
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = COLOR_BORDER
        }

        fun startNewPage(firstPage: Boolean = false) {
            finishCurrentPage()
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = pdf.startPage(info)
            canvas = currentPage!!.canvas

            if (firstPage) {
                fillPaint.color = COLOR_NAVY
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, fillPaint)
                canvas.drawText(agencyName, MARGIN, 34f, titlePaint)
                canvas.drawText("$reportTitle", MARGIN, 52f, subtitlePaint)
                canvas.drawText(
                    "Generated: ${DateUtils.formatDateTime(System.currentTimeMillis())}  |  Offline Record",
                    MARGIN,
                    68f,
                    subtitlePaint
                )
                y = 104f
            } else {
                fillPaint.color = COLOR_NAVY
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 32f, fillPaint)
                canvas.drawText("$agencyName — $reportTitle", MARGIN, 20f, subtitlePaint)
                y = 50f
            }
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 42f) {
                startNewPage(firstPage = false)
            }
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            canvas.drawLine(MARGIN, PAGE_HEIGHT - 30f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 30f, strokePaint)
            canvas.drawText("$agencyName • Service Agency Management", MARGIN, PAGE_HEIGHT - 16f, mutedPaint)
            val pgLabel = "Page $pageNumber"
            val w = mutedPaint.measureText(pgLabel)
            canvas.drawText(pgLabel, PAGE_WIDTH - MARGIN - w, PAGE_HEIGHT - 16f, mutedPaint)
            pdf.finishPage(page)
            currentPage = null
        }

        fun drawKpiGrid(report: PeriodReport) {
            ensureSpace(72f)
            val items = listOf(
                Triple("TOTAL", report.totalOrders.toString(), COLOR_NAVY),
                Triple("NOW", report.nowCount.toString(), COLOR_BLUE),
                Triple("COMPLETE", report.completedCount.toString(), COLOR_GREEN),
                Triple("CANCELLED", report.cancelledCount.toString(), COLOR_RED),
                Triple("UNCOMPLETE", report.uncompletedCount.toString(), COLOR_DARK_RED),
                Triple("COMP. RATE", String.format(Locale.US, "%.0f%%", report.completionPercent), COLOR_GREEN)
            )
            val gap = 6f
            val boxW = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size
            val boxH = 52f
            items.forEachIndexed { idx, (label, value, color) ->
                val left = MARGIN + idx * (boxW + gap)
                val rect = RectF(left, y, left + boxW, y + boxH)
                fillPaint.color = COLOR_SURFACE
                canvas.drawRoundRect(rect, 5f, 5f, fillPaint)
                canvas.drawRoundRect(rect, 5f, 5f, strokePaint)
                fillPaint.color = color
                canvas.drawRect(left, y, left + boxW, y + 4f, fillPaint)

                val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    textSize = 15f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(value, left + 8f, y + 27f, valPaint)
                canvas.drawText(label, left + 8f, y + 42f, mutedPaint)
            }
            y += boxH + 14f
        }

        fun drawStatusBar(report: PeriodReport) {
            if (report.totalOrders <= 0) return
            ensureSpace(34f)
            val barH = 12f
            val total = report.totalOrders.toFloat()
            val segments = listOf(
                Pair(report.nowCount / total, COLOR_BLUE),
                Pair(report.completedCount / total, COLOR_GREEN),
                Pair(report.cancelledCount / total, COLOR_RED),
                Pair(report.uncompletedCount / total, COLOR_DARK_RED)
            )
            var curX = MARGIN
            segments.forEach { (fraction, color) ->
                val w = CONTENT_WIDTH * fraction
                if (w > 0.5f) {
                    fillPaint.color = color
                    canvas.drawRect(curX, y, curX + w, y + barH, fillPaint)
                    curX += w
                }
            }
            y += barH + 10f
            canvas.drawText(
                String.format(
                    Locale.US,
                    "Overall Completion: %.1f%%   |   Finalized Orders Completion: %.1f%%",
                    report.completionPercent,
                    report.finalizedCompletionPercent
                ),
                MARGIN,
                y + 4f,
                mutedPaint
            )
            y += 18f
        }

        fun drawSectionHeader(title: String) {
            ensureSpace(34f)
            y += 6f
            canvas.drawText(title, MARGIN, y + 10f, sectionPaint)
            fillPaint.color = COLOR_NAVY
            canvas.drawRect(MARGIN, y + 14f, MARGIN + 36f, y + 16f, fillPaint)
            y += 22f
        }

        fun drawBodyText(text: String) {
            val wrapped = wrapText(text, CONTENT_WIDTH - 4f, bodyPaint)
            wrapped.forEach { line ->
                ensureSpace(14f)
                canvas.drawText(line, MARGIN, y + 9f, bodyPaint)
                y += 13f
            }
            y += 3f
        }

        fun drawTable(headers: List<String>, widths: FloatArray, rows: List<List<String>>) {
            val headerH = 20f
            val rowH = 18f

            fun drawHeader() {
                fillPaint.color = COLOR_NAVY
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + headerH, fillPaint)
                var x = MARGIN
                headers.forEachIndexed { idx, h ->
                    val w = CONTENT_WIDTH * widths[idx]
                    canvas.drawText(h, x + 5f, y + 13f, headerTextPaint)
                    x += w
                }
                y += headerH
            }

            ensureSpace(headerH + rowH)
            drawHeader()

            rows.forEachIndexed { rIdx, row ->
                if (y + rowH > PAGE_HEIGHT - 44f) {
                    startNewPage(firstPage = false)
                    drawHeader()
                }
                fillPaint.color = if (rIdx % 2 == 1) COLOR_SURFACE else Color.WHITE
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, fillPaint)
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, strokePaint)
                var x = MARGIN
                row.forEachIndexed { cIdx, cell ->
                    val w = CONTENT_WIDTH * widths[cIdx]
                    canvas.drawText(cell, x + 5f, y + 12f, bodyPaint)
                    x += w
                }
                y += rowH
            }
            y += 10f
        }

        private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
            val words = text.split(" ")
            val lines = mutableListOf<String>()
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) lines.add(current.toString())
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty()) lines.add(current.toString())
            return if (lines.isEmpty()) listOf("") else lines
        }
    }
}
