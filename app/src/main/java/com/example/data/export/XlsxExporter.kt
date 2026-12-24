package com.example.data.export

import android.content.Context
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.db.OrderHistoryEntity
import com.example.data.model.ExportedFileInfo
import com.example.data.model.OrderStatus
import com.example.data.model.PeriodReport
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import java.io.File
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin Office Open XML (.xlsx) generator.
 * Produces spec-compliant multi-sheet Excel workbooks offline with zero heavy dependencies.
 */
object XlsxExporter {
    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    data class SheetData(
        val name: String,
        val headers: List<String>,
        val rows: List<List<Any?>>,
        val columnWidths: List<Int> = emptyList()
    )

    fun exportEmployees(context: Context, employees: List<EmployeeEntity>): ExportedFileInfo {
        val fileName = "TRUSTORA_Employees_${DateUtils.formatFileTimestamp()}.xlsx"
        val sheets = listOf(buildEmployeesSheet(employees))
        return writeToCache(context, fileName, sheets)
    }

    fun exportClients(context: Context, clients: List<ClientEntity>, orders: List<OrderEntity>): ExportedFileInfo {
        val fileName = "TRUSTORA_Clients_${DateUtils.formatFileTimestamp()}.xlsx"
        val sheets = listOf(buildClientsSheet(clients, orders))
        return writeToCache(context, fileName, sheets)
    }

    fun exportOrders(context: Context, orders: List<OrderEntity>, employees: List<EmployeeEntity>): ExportedFileInfo {
        val fileName = "TRUSTORA_Orders_${DateUtils.formatFileTimestamp()}.xlsx"
        val empLookup = employees.associateBy { it.employeeId }
        val sheets = listOf(
            buildOrdersSheet("All Orders", orders, empLookup),
            buildOrdersSheet("NOW", orders.filter { it.status == OrderStatus.NOW.name }, empLookup),
            buildOrdersSheet("COMPLETE", orders.filter { it.status == OrderStatus.COMPLETE.name }, empLookup),
            buildOrdersSheet("CANCELLED", orders.filter { it.status == OrderStatus.CANCELLED.name }, empLookup),
            buildOrdersSheet("UNCOMPLETE", orders.filter { it.status == OrderStatus.UNCOMPLETE.name }, empLookup)
        )
        return writeToCache(context, fileName, sheets)
    }

    fun exportReport(
        context: Context,
        report: PeriodReport,
        employees: List<EmployeeEntity>
    ): ExportedFileInfo {
        val slug = report.period.name.lowercase(Locale.US)
        val fileName = "TRUSTORA_Report_${slug}_${DateUtils.formatFileTimestamp()}.xlsx"
        val empLookup = employees.associateBy { it.employeeId }
        val summarySheet = SheetData(
            name = "Summary",
            headers = listOf("Metric", "Value"),
            rows = listOf(
                listOf("Report Title", report.title),
                listOf("Generated At", DateUtils.formatDateTime(System.currentTimeMillis())),
                listOf("Total Orders", report.totalOrders),
                listOf("NOW (Active)", report.nowCount),
                listOf("COMPLETE", report.completedCount),
                listOf("CANCELLED", report.cancelledCount),
                listOf("UNCOMPLETE", report.uncompletedCount),
                listOf("Completion Rate (All)", String.format(Locale.US, "%.1f%%", report.completionPercent)),
                listOf("Completion Rate (Finalized)", String.format(Locale.US, "%.1f%%", report.finalizedCompletionPercent))
            ),
            columnWidths = listOf(30, 36)
        )
        val clientSheet = SheetData(
            name = "Client History",
            headers = listOf("Client ID", "Client Name", "Type", "Total Orders", "NOW", "COMPLETE", "CANCELLED", "UNCOMPLETE"),
            rows = report.clientRows.map {
                listOf(it.clientId, it.clientName, it.clientType, it.totalOrders, it.nowCount, it.completedCount, it.cancelledCount, it.uncompletedCount)
            },
            columnWidths = listOf(14, 28, 16, 14, 10, 12, 12, 14)
        )
        val empSheet = SheetData(
            name = "Employee History",
            headers = listOf("Employee ID", "Name", "Rating", "Availability", "Assignments", "NOW", "COMPLETE", "CANCELLED", "UNCOMPLETE"),
            rows = report.employeeRows.map {
                listOf(
                    it.employeeId,
                    it.employeeName,
                    it.rating.label,
                    if (it.isAvailable) "Available" else "Not Available",
                    it.totalAssignments,
                    it.nowCount,
                    it.completedCount,
                    it.cancelledCount,
                    it.uncompletedCount
                )
            },
            columnWidths = listOf(14, 24, 12, 16, 14, 10, 12, 12, 14)
        )
        val ordersSheet = buildOrdersSheet("Period Orders", report.filteredOrders, empLookup)
        return writeToCache(context, fileName, listOf(summarySheet, clientSheet, empSheet, ordersSheet))
    }

    fun exportCompleteWorkbook(
        context: Context,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        orders: List<OrderEntity>,
        history: List<OrderHistoryEntity>
    ): ExportedFileInfo {
        val fileName = "TRUSTORA_All_Records_${DateUtils.formatFileTimestamp()}.xlsx"
        val empLookup = employees.associateBy { it.employeeId }
        val overview = SheetData(
            name = "Overview",
            headers = listOf("Metric", "Count"),
            rows = listOf(
                listOf("Exported At", DateUtils.formatDateTime(System.currentTimeMillis())),
                listOf("Total Orders", orders.size),
                listOf("NOW Orders", orders.count { it.status == OrderStatus.NOW.name }),
                listOf("COMPLETE Orders", orders.count { it.status == OrderStatus.COMPLETE.name }),
                listOf("CANCELLED Orders", orders.count { it.status == OrderStatus.CANCELLED.name }),
                listOf("UNCOMPLETE Orders", orders.count { it.status == OrderStatus.UNCOMPLETE.name }),
                listOf("Total Employees", employees.size),
                listOf("Available Employees", employees.count { it.isAvailable }),
                listOf("Total Clients", clients.size),
                listOf("History Events", history.size)
            ),
            columnWidths = listOf(26, 26)
        )
        val historySheet = SheetData(
            name = "Order History",
            headers = listOf("Timestamp", "Order ID", "From Status", "To Status", "Note"),
            rows = history.map {
                listOf(DateUtils.formatDateTime(it.timestamp), it.orderId, it.fromStatus ?: "-", it.toStatus, it.note)
            },
            columnWidths = listOf(22, 14, 14, 14, 48)
        )
        return writeToCache(
            context,
            fileName,
            listOf(
                overview,
                buildEmployeesSheet(employees),
                buildClientsSheet(clients, orders),
                buildOrdersSheet("Orders", orders, empLookup),
                historySheet
            )
        )
    }

    private fun buildEmployeesSheet(employees: List<EmployeeEntity>): SheetData {
        return SheetData(
            name = "Employees",
            headers = listOf("Employee ID", "Name", "Age", "Gender", "Mobile", "Rating", "Availability", "Created At"),
            rows = employees.map {
                listOf(
                    it.employeeId,
                    it.name,
                    it.age,
                    it.gender,
                    it.mobile,
                    it.ratingEnum().label,
                    if (it.isAvailable) "Available" else "Not Available",
                    DateUtils.formatDateTime(it.createdAt)
                )
            },
            columnWidths = listOf(14, 24, 8, 10, 16, 12, 16, 22)
        )
    }

    private fun buildClientsSheet(clients: List<ClientEntity>, orders: List<OrderEntity>): SheetData {
        val countByClient = orders.groupingBy { it.clientId }.eachCount()
        return SheetData(
            name = "Clients",
            headers = listOf("Client ID", "Client / Hotel Name", "Type", "Location / Address", "Contact Person", "Mobile", "Total Orders"),
            rows = clients.map {
                listOf(
                    it.clientId,
                    it.name,
                    it.clientType,
                    it.location,
                    it.contactPerson,
                    it.mobile,
                    countByClient[it.clientId] ?: 0
                )
            },
            columnWidths = listOf(14, 28, 16, 30, 22, 16, 14)
        )
    }

    private fun buildOrdersSheet(
        sheetName: String,
        orders: List<OrderEntity>,
        empLookup: Map<String, EmployeeEntity>
    ): SheetData {
        return SheetData(
            name = sheetName,
            headers = listOf(
                "Order ID",
                "Status",
                "Client ID",
                "Client Name",
                "Client Type",
                "Categories",
                "Req. Qty",
                "Assigned Employees",
                "Start Date & Time",
                "Duration (Days)",
                "Expiry Date & Time",
                "Cancel Reason",
                "Notes"
            ),
            rows = orders.map { o ->
                val cats = ListJsonCodec.decode(o.requiredCategoriesJson).joinToString(", ")
                val emps = ListJsonCodec.decode(o.assignedEmployeeIdsJson).joinToString(", ") { id ->
                    val name = empLookup[id]?.name
                    if (name != null) "$id ($name)" else id
                }
                listOf(
                    o.orderId,
                    o.status,
                    o.clientId,
                    o.clientNameSnapshot,
                    o.clientTypeSnapshot,
                    cats,
                    o.requiredQuantity,
                    emps,
                    DateUtils.formatDateTime(o.startTimeMillis),
                    o.durationDays,
                    DateUtils.formatDateTime(o.expiryTimeMillis),
                    o.cancellationReason ?: "",
                    o.notes
                )
            },
            columnWidths = listOf(14, 14, 12, 24, 14, 26, 10, 32, 22, 14, 22, 24, 30)
        )
    }

    private fun writeToCache(context: Context, fileName: String, sheets: List<SheetData>): ExportedFileInfo {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { writeWorkbook(it, sheets) }
        return ExportedFileInfo(
            fileName = fileName,
            displayPath = "Excel Workbook (.xlsx)",
            sizeBytes = file.length(),
            mimeType = MIME_XLSX,
            createdAtMillis = System.currentTimeMillis(),
            cacheFilePath = file.absolutePath
        )
    }

    fun writeWorkbook(outputStream: OutputStream, sheets: List<SheetData>) {
        val usedNames = HashSet<String>()
        val safeSheets = sheets.mapIndexed { idx, s ->
            val sanitized = sanitizeSheetName(s.name, idx + 1, usedNames)
            s.copy(name = sanitized)
        }

        ZipOutputStream(outputStream.buffered()).use { zos ->
            writeEntry(zos, "[Content_Types].xml", buildContentTypesXml(safeSheets.size))
            writeEntry(zos, "_rels/.rels", buildRootRelsXml())
            writeEntry(zos, "xl/workbook.xml", buildWorkbookXml(safeSheets))
            writeEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(safeSheets.size))
            writeEntry(zos, "xl/styles.xml", buildStylesXml())
            safeSheets.forEachIndexed { index, sheet ->
                writeEntry(zos, "xl/worksheets/sheet${index + 1}.xml", buildSheetXml(sheet))
            }
            zos.finish()
        }
    }

    private fun writeEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun sanitizeSheetName(raw: String, fallbackIndex: Int, used: MutableSet<String>): String {
        var name = raw.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().take(28)
        if (name.isEmpty()) name = "Sheet$fallbackIndex"
        var unique = name
        var suffix = 2
        while (!used.add(unique.lowercase(Locale.US))) {
            unique = "${name.take(25)}_$suffix"
            suffix++
        }
        return unique
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheets: List<SheetData>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { idx, s ->
            append("""<sheet name="${escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    /**
     * Style 0: default body, Style 1: bold white on navy header (#162E52), Style 2: zebra row tint (#F4F6FA)
     */
    private fun buildStylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2">""" +
            """<font><sz val="10"/><color rgb="FF1A2233"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="4">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF162E52"/><bgColor indexed="64"/></patternFill></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FFF4F6FA"/><bgColor indexed="64"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border>""" +
            """<left style="thin"><color rgb="FFD6DCE8"/></left>""" +
            """<right style="thin"><color rgb="FFD6DCE8"/></right>""" +
            """<top style="thin"><color rgb="FFD6DCE8"/></top>""" +
            """<bottom style="thin"><color rgb="FFD6DCE8"/></bottom>""" +
            """<diagonal/></border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="3">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>""" +
            """<xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>""" +
            """</cellXfs>""" +
            """</styleSheet>"""

    private fun buildSheetXml(sheet: SheetData): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        // Freeze top header row
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        if (sheet.headers.isNotEmpty()) {
            append("<cols>")
            sheet.headers.indices.forEach { i ->
                val width = sheet.columnWidths.getOrElse(i) { 18 }
                append("""<col min="${i + 1}" max="${i + 1}" width="$width" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")

        // Header row
        if (sheet.headers.isNotEmpty()) {
            append("""<row r="1" ht="24" customHeight="1">""")
            sheet.headers.forEachIndexed { colIdx, header ->
                val ref = "${columnLetter(colIdx)}1"
                append("""<c r="$ref" t="inlineStr" s="1"><is><t>${escapeXml(header)}</t></is></c>""")
            }
            append("</row>")
        }

        // Data rows
        sheet.rows.forEachIndexed { rowIdx, row ->
            val excelRow = rowIdx + 2
            val styleIdx = if (rowIdx % 2 == 1) 2 else 0
            append("""<row r="$excelRow">""")
            row.forEachIndexed { colIdx, value ->
                val ref = "${columnLetter(colIdx)}$excelRow"
                when (value) {
                    null -> append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t></t></is></c>""")
                    is Number -> {
                        if (value.toDouble().isFinite()) {
                            append("""<c r="$ref" s="$styleIdx"><v>$value</v></c>""")
                        } else {
                            append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t></t></is></c>""")
                        }
                    }
                    else -> {
                        append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t>${escapeXml(value.toString())}</t></is></c>""")
                    }
                }
            }
            append("</row>")
        }

        append("</sheetData>")
        if (sheet.headers.isNotEmpty()) {
            val lastCol = columnLetter(sheet.headers.size - 1)
            val lastRow = (sheet.rows.size + 1).coerceAtLeast(1)
            append("""<autoFilter ref="A1:$lastCol$lastRow"/>""")
        }
        append("</worksheet>")
    }

    private fun columnLetter(zeroBasedIndex: Int): String {
        var idx = zeroBasedIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.append(('A' + (idx % 26)))
            idx = (idx / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\n', '\r', '\t' -> sb.append(ch)
                else -> if (ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }
}
