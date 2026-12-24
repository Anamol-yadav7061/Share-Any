package com.example

import com.example.core.AdvancedHistoryQuery
import com.example.core.DiagnosticRedactor
import com.example.core.HistoryDateWindow
import com.example.core.HistorySizeBracket
import com.example.core.HistorySortOrder
import com.example.core.OneTimePairingManager
import com.example.core.ReceiverApprovalRule
import com.example.core.TransferTelemetryAnalyzer
import com.example.data.FileCategory
import com.example.data.TransferDirection
import com.example.data.TransferMode
import com.example.data.TransferRecord
import com.example.data.TransferStatus
import com.example.transfer.offline.ArchiveManager
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Date

class FeaturePoliciesTest {

    @Test
    fun oneTimePairingTicket_consumesOnceAndRespectsExpiryAndRevoke() {
        var now = 1_000_000L
        val mgr = OneTimePairingManager(clock = { now })

        val ticket = mgr.generate(ttlMinutes = 5)
        assertEquals(6, ticket.code.length)
        assertEquals(ticket.code, mgr.peekActive()?.code)

        // Wrong code must fail without consuming
        assertFalse(mgr.consume("WRONG1"))
        // Valid code consumes once
        assertTrue(mgr.consume(ticket.code.lowercase()))
        assertFalse(mgr.consume(ticket.code))
        assertNull(mgr.peekActive())

        // Expiry check
        val expiredTicket = mgr.generate(ttlMinutes = 1)
        now += 61_000L
        assertFalse(mgr.consume(expiredTicket.code))
        assertNull(mgr.peekActive())

        // Revoke check
        val revokedTicket = mgr.generate(ttlMinutes = 5)
        mgr.revoke()
        assertFalse(mgr.consume(revokedTicket.code))
    }

    @Test
    fun receiverApprovalRules_matchConfirmedDefaults() {
        assertTrue(TransferTelemetryAnalyzer.shouldAutoAccept(ReceiverApprovalRule.TRUSTED_ONLY, senderIsTrustedOrPaired = true))
        assertFalse(TransferTelemetryAnalyzer.shouldAutoAccept(ReceiverApprovalRule.TRUSTED_ONLY, senderIsTrustedOrPaired = false))
        assertFalse(TransferTelemetryAnalyzer.shouldAutoAccept(ReceiverApprovalRule.ASK_EVERY_TIME, senderIsTrustedOrPaired = true))
        assertFalse(TransferTelemetryAnalyzer.shouldAutoAccept(ReceiverApprovalRule.HOLD_ALL_IN_INBOX, senderIsTrustedOrPaired = true))
    }

    @Test
    fun historyFiltersAndUsageReport_computeAccurateResults() {
        val now = 10_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val r1 = TransferRecord(
            id = "1",
            fileName = "report.pdf",
            fileSize = 2L * 1024L * 1024L,
            category = FileCategory.PDF.name,
            mode = TransferMode.OFFLINE_HTTP.name,
            direction = TransferDirection.SENT.name,
            status = TransferStatus.COMPLETED.name,
            sha256 = "abc123deadbeef",
            avgSpeedBytesPerSec = 10_000_000.0,
            peakSpeedBytesPerSec = 14_000_000.0,
            transportLabel = "Local Wi-Fi",
            createdAt = Timestamp(Date(now - 3_600_000L)),
        )
        val r2 = TransferRecord(
            id = "2",
            fileName = "clip.mp4",
            fileSize = 80L * 1024L * 1024L,
            category = FileCategory.VIDEO.name,
            mode = TransferMode.ONLINE_LINK.name,
            direction = TransferDirection.RECEIVED.name,
            status = TransferStatus.COMPLETED.name,
            sha256 = "ff00112233",
            avgSpeedBytesPerSec = 2_000_000.0,
            peakSpeedBytesPerSec = 3_500_000.0,
            transportLabel = "Online HTTPS",
            createdAt = Timestamp(Date(now - 10L * dayMs)),
        )
        val list = listOf(r1, r2)

        // Search by SHA-256 fragment
        val byHash = TransferTelemetryAnalyzer.filterAndSortHistory(
            list,
            AdvancedHistoryQuery(text = "deadbeef"),
            nowMillis = now,
        )
        assertEquals(listOf("1"), byHash.map { it.id })

        // Filter by size bracket & date window
        val large = TransferTelemetryAnalyzer.filterAndSortHistory(
            list,
            AdvancedHistoryQuery(sizeBracket = HistorySizeBracket.LARGE),
            nowMillis = now,
        )
        assertEquals(listOf("2"), large.map { it.id })

        val today = TransferTelemetryAnalyzer.filterAndSortHistory(
            list,
            AdvancedHistoryQuery(dateWindow = HistoryDateWindow.TODAY),
            nowMillis = now,
        )
        assertEquals(listOf("1"), today.map { it.id })

        // Sort fastest
        val fastest = TransferTelemetryAnalyzer.filterAndSortHistory(
            list,
            AdvancedHistoryQuery(sortOrder = HistorySortOrder.FASTEST),
            nowMillis = now,
        )
        assertEquals(listOf("1", "2"), fastest.map { it.id })

        // Usage & speed report
        val report = TransferTelemetryAnalyzer.buildUsageAndSpeedReport(list, nowMillis = now)
        assertEquals(r1.fileSize, report.todayBytes)
        assertEquals(r1.fileSize, report.totalOfflineBytes)
        assertEquals(r2.fileSize, report.totalOnlineBytes)
        assertEquals(r1.fileSize, report.estimatedCellularSavedBytes)
        assertEquals("Local Wi-Fi", report.fastestModeLabel)
    }

    @Test
    fun diagnosticRedactor_masksSensitiveFields() {
        val raw = "Peer 192.168.1.42 user alice@example.com opened /s/secretToken12345?passcode=9876 file content://com.android.providers/doc/1"
        val safe = DiagnosticRedactor.redact(raw)

        assertFalse(safe.contains("192.168.1.42"))
        assertTrue(safe.contains("192.168.x.x"))
        assertFalse(safe.contains("alice@example.com"))
        assertTrue(safe.contains("[redacted-email]"))
        assertFalse(safe.contains("secretToken12345"))
        assertFalse(safe.contains("9876"))
        assertFalse(safe.contains("com.android.providers/doc/1"))
    }

    @Test
    fun archiveManager_blocksZipSlipTraversal() {
        val tempRoot = Files.createTempDirectory("shareany_zip_test").toFile()
        try {
            org.junit.Assert.assertNotNull(ArchiveManager.isSafeEntryPath(tempRoot, "docs/hello.txt"))
            assertNull(ArchiveManager.isSafeEntryPath(tempRoot, "../evil.sh"))
            assertNull(ArchiveManager.isSafeEntryPath(tempRoot, "a/../../escape.txt"))
            assertNull(ArchiveManager.isSafeEntryPath(tempRoot, "/etc/passwd"))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
