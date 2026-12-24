package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.TrustoraDatabase
import com.example.data.export.BackupZipManager
import com.example.data.export.PdfReportExporter
import com.example.data.export.XlsxExporter
import com.example.data.model.AgencySettings
import com.example.data.model.EmployeeRating
import com.example.data.model.ImportMode
import com.example.data.model.OrderStatus
import com.example.data.model.ReportPeriod
import com.example.data.repository.TrustoraRepository
import com.example.data.util.DateUtils
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Keep pinned to 36 for Robolectric 4.16.1
class ExampleRobolectricTest {

    @Test
    fun `app name matches Trustora`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Trustora", context.getString(R.string.app_name))
    }

    @Test
    fun `complete offline workflow including expiry, reports, ZIP backup, merge, and replace`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = TrustoraDatabase.createInMemory(context)
        val repo = TrustoraRepository(db)

        val now = 1_766_580_000_000L // deterministic base timestamp

        // 1. Add employees & verify auto IDs
        val emp1 = repo.addEmployee("Arjun Sharma", 29, "Male", "9876543210", EmployeeRating.BEST, true)
        val emp2 = repo.addEmployee("Priya Nair", 26, "Female", "9876501234", EmployeeRating.GOOD, false)
        assertEquals("EMP-0001", emp1.employeeId)
        assertEquals("EMP-0002", emp2.employeeId)

        // Update rating & availability
        repo.updateEmployeeRating(emp2.employeeId, EmployeeRating.BETTER)
        repo.updateEmployeeAvailability(emp2.employeeId, true)

        // 2. Add client
        val cli1 = repo.addClient("Grand Horizon Hotel", "Hotel", "MG Road, Mumbai", "Rohan Mehta", "9123456789")
        assertEquals("CLI-0001", cli1.clientId)

        // 3. Create active order (7 days default)
        val ord1 = repo.createOrder(
            client = cli1,
            categories = listOf("Cook", "Housekeeper"),
            requiredQuantity = 2,
            assignedEmployeeIds = listOf(emp1.employeeId, emp2.employeeId),
            startTimeMillis = now,
            durationDays = 7,
            notes = "Morning shift uniform required",
            nowMillis = now
        )
        assertEquals("ORD-0001", ord1.orderId)
        assertEquals(OrderStatus.NOW.name, ord1.status)
        assertEquals(now + 7L * DateUtils.MILLIS_PER_DAY, ord1.expiryTimeMillis)

        // 4. Create second order & complete it
        val ord2 = repo.createOrder(
            client = cli1,
            categories = listOf("Security Guard"),
            requiredQuantity = 1,
            assignedEmployeeIds = listOf(emp1.employeeId),
            startTimeMillis = now,
            durationDays = 3,
            notes = "Gate duty",
            nowMillis = now
        )
        repo.completeOrder(ord2.orderId, "Finished smoothly", nowMillis = now + 3_600_000L)

        // 5. Create third order & cancel with reason
        val ord3 = repo.createOrder(
            client = cli1,
            categories = listOf("Gardener"),
            requiredQuantity = 1,
            assignedEmployeeIds = listOf(emp2.employeeId),
            startTimeMillis = now,
            durationDays = 5,
            notes = "",
            nowMillis = now
        )
        repo.cancelOrder(ord3.orderId, "Client rescheduled event", nowMillis = now + 1_000L)

        // 6. Advance time past ord1 expiry (8 days later) -> auto move NOW -> UNCOMPLETE
        val afterExpiry = now + 8L * DateUtils.MILLIS_PER_DAY
        val expiredCount = repo.processExpiredOrders(afterExpiry)
        assertEquals(1, expiredCount)
        assertEquals(OrderStatus.UNCOMPLETE.name, repo.getAllOrders().first { it.orderId == ord1.orderId }.status)

        // 7. Extend uncompleted order by 5 days -> returns to NOW
        repo.extendUncompleteOrder(ord1.orderId, additionalDays = 5, extendFromNow = true, extensionNote = "Client extended", nowMillis = afterExpiry)
        val extended = repo.getAllOrders().first { it.orderId == ord1.orderId }
        assertEquals(OrderStatus.NOW.name, extended.status)
        assertTrue(extended.expiryTimeMillis > afterExpiry)

        // 8. Verify Dashboard stats & Reports accuracy (strictly real DB counts)
        val stats = repo.computeDashboardStats(repo.getAllOrders(), repo.getAllEmployees(), repo.getAllClients(), afterExpiry)
        assertEquals(3, stats.totalOrders)
        assertEquals(1, stats.activeOrders)
        assertEquals(1, stats.completedOrders)
        assertEquals(1, stats.cancelledOrders)
        assertEquals(0, stats.uncompletedOrders)
        assertEquals(2, stats.totalEmployees)
        assertEquals(2, stats.availableEmployees)

        val report = repo.computePeriodReport(ReportPeriod.ALL, repo.getAllOrders(), repo.getAllEmployees(), repo.getAllClients(), nowMillis = afterExpiry)
        assertEquals(3, report.totalOrders)
        assertEquals(1, report.clientRows.size)
        assertEquals(2, report.employeeRows.size)
        assertEquals(33.33f, report.completionPercent, 0.5f)

        // 9. Export ZIP + JSON full backup & validate SHA-256
        val zipOut = ByteArrayOutputStream()
        BackupZipManager.writeBackupZip(
            outputStream = zipOut,
            employees = repo.getAllEmployees(),
            clients = repo.getAllClients(),
            orders = repo.getAllOrders(),
            history = repo.getAllOrderHistory(),
            settings = repo.getAllSettings(),
            nowMillis = afterExpiry
        )
        val zipBytes = zipOut.toByteArray()
        assertTrue(zipBytes.isNotEmpty())

        val parsed = BackupZipManager.parseAndValidateBackup(ByteArrayInputStream(zipBytes), "TRUSTORA_Backup_Test.zip")
        assertTrue(parsed.isSuccess)
        val payload = parsed.getOrThrow()
        assertTrue(payload.checksumVerified)
        assertEquals(2, payload.employees.size)
        assertEquals(1, payload.clients.size)
        assertEquals(3, payload.orders.size)
        assertTrue(payload.orderHistory.size >= 5)

        // 10. Simulate fresh phone DB -> REPLACE_ALL restore
        val freshDb = TrustoraDatabase.createInMemory(context)
        val freshRepo = TrustoraRepository(freshDb)
        val replaceResult = freshRepo.applyBackup(payload, ImportMode.REPLACE_ALL)
        assertEquals(2, replaceResult.employeesAdded)
        assertEquals(1, replaceResult.clientsAdded)
        assertEquals(3, replaceResult.ordersAdded)
        assertEquals(3, freshRepo.getAllOrders().size)

        // Ensure sequence IDs never collide after restore
        val emp3 = freshRepo.addEmployee("Vikram Rao", 32, "Male", "9998887776", EmployeeRating.NORMAL, true)
        assertEquals("EMP-0003", emp3.employeeId)

        // 11. Merge same backup again -> zero duplicates created!
        val mergeResult = freshRepo.applyBackup(payload, ImportMode.MERGE, updateExistingIfNewer = false)
        assertEquals(0, mergeResult.employeesAdded)
        assertEquals(2, mergeResult.employeesSkipped)
        assertEquals(0, mergeResult.clientsAdded)
        assertEquals(1, mergeResult.clientsSkipped)
        assertEquals(0, mergeResult.ordersAdded)
        assertEquals(3, mergeResult.ordersSkipped)
        assertEquals(3, freshRepo.getAllEmployees().size) // emp3 preserved!

        // 12. Verify XLSX workbook export is valid OOXML ZIP
        val xlsxFile = XlsxExporter.exportCompleteWorkbook(
            context,
            freshRepo.getAllEmployees(),
            freshRepo.getAllClients(),
            freshRepo.getAllOrders(),
            freshRepo.getAllOrderHistory()
        )
        assertTrue(File(xlsxFile.cacheFilePath).exists())
        val xlsxEntries = mutableListOf<String>()
        ZipInputStream(File(xlsxFile.cacheFilePath).inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                xlsxEntries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue(xlsxEntries.contains("[Content_Types].xml"))
        assertTrue(xlsxEntries.contains("xl/workbook.xml"))
        assertTrue(xlsxEntries.contains("xl/worksheets/sheet1.xml"))

        // 13. Verify PDF report export produces non-empty PDF file
        val pdfFile = PdfReportExporter.exportReportPdf(
            context = context,
            report = report,
            employees = freshRepo.getAllEmployees(),
            clients = freshRepo.getAllClients(),
            settings = AgencySettings(),
            includeDirectory = true
        )
        val pdfDiskFile = File(pdfFile.cacheFilePath)
        assertTrue(pdfDiskFile.exists() && pdfDiskFile.length() > 100)
        val pdfHeader = pdfDiskFile.inputStream().use { ins ->
            val b = ByteArray(5)
            ins.read(b)
            String(b, Charsets.US_ASCII)
        }
        assertEquals("%PDF-", pdfHeader)

        db.close()
        freshDb.close()
    }

    @Test
    fun `backup validator rejects corrupted JSON and zip slip paths`() {
        // Corrupt / wrong file
        val badResult = BackupZipManager.parseAndValidateBackup(
            ByteArrayInputStream("not a valid backup".toByteArray()),
            "corrupt.json"
        )
        assertTrue(badResult.isFailure)

        // Zip-slip malicious path check
        val slipZip = ByteArrayOutputStream()
        ZipOutputStream(slipZip).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.json"))
            zos.write("""{"employees":[]}""".toByteArray())
            zos.closeEntry()
        }
        val slipResult = BackupZipManager.parseAndValidateBackup(
            ByteArrayInputStream(slipZip.toByteArray()),
            "malicious.zip"
        )
        assertTrue(slipResult.isFailure)
        assertFalse(slipResult.isSuccess)

        // UTF-8 BOM standalone JSON backup must still import cleanly
        val bomJson = "\uFEFF" + """{"appId":"TRUSTORA_SERVICE_AGENCY","backupVersion":1,"employees":[{"employeeId":"EMP-0099","name":"Test BOM","age":30,"gender":"Male","mobile":"9999999999"}],"clients":[],"orders":[]}"""
        val bomResult = BackupZipManager.parseAndValidateBackup(
            ByteArrayInputStream(bomJson.toByteArray(Charsets.UTF_8)),
            "bom_backup.json"
        )
        assertTrue(bomResult.isSuccess)
        assertEquals(1, bomResult.getOrThrow().employees.size)
    }

    @Test
    fun `file backed Room database persists data across close and reopen`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "trustora_restart_test.db"
        context.deleteDatabase(dbName)

        val db1 = Room.databaseBuilder(context, TrustoraDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo1 = TrustoraRepository(db1)
        val emp = repo1.addEmployee("Neha Verma", 28, "Female", "9811122233", EmployeeRating.BEST, true)
        val cli = repo1.addClient("Sea View Resort", "Resort", "Goa", "Kabir", "9822233344")
        val ord = repo1.createOrder(cli, listOf("Cook"), 1, listOf(emp.employeeId), System.currentTimeMillis(), 7, "Persist test")
        db1.close()

        // Reopen database (simulating app restart)
        val db2 = Room.databaseBuilder(context, TrustoraDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo2 = TrustoraRepository(db2)
        assertNotNull(repo2.getAllEmployees().firstOrNull { it.employeeId == emp.employeeId })
        assertNotNull(repo2.getAllClients().firstOrNull { it.clientId == cli.clientId })
        assertNotNull(repo2.getAllOrders().firstOrNull { it.orderId == ord.orderId })
        db2.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `saved app files list generated ZIP XLSX PDF and delete safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exportsDir = com.example.data.export.FileShareHelper.getExportsDir(context)
        val zipFile = File(exportsDir, "TRUSTORA_Backup_test_list.zip").apply { writeText("zip") }
        val xlsxFile = File(exportsDir, "TRUSTORA_Orders_test_list.xlsx").apply { writeText("xlsx") }
        val pdfFile = File(exportsDir, "TRUSTORA_Report_test_list.pdf").apply { writeText("pdf") }

        val listed = com.example.data.export.FileShareHelper.listSavedFiles(context)
        assertTrue(listed.any { it.fileName == zipFile.name })
        assertTrue(listed.any { it.fileName == xlsxFile.name })
        assertTrue(listed.any { it.fileName == pdfFile.name })

        // Safe delete works inside app exports dir
        assertTrue(com.example.data.export.FileShareHelper.deleteSavedFile(context, zipFile.absolutePath))
        assertFalse(zipFile.exists())

        // Safe delete rejects files outside app exports/backups dirs
        val outsideFile = File(context.filesDir, "should_not_delete.txt").apply { writeText("keep") }
        assertFalse(com.example.data.export.FileShareHelper.deleteSavedFile(context, outsideFile.absolutePath))
        assertTrue(outsideFile.exists())

        xlsxFile.delete()
        pdfFile.delete()
        outsideFile.delete()
    }
}
