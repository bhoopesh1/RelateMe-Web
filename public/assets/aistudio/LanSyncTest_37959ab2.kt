package com.example

import com.example.data.lansync.LanCallingNameDto
import com.example.data.lansync.LanCustomTemplateDto
import com.example.data.lansync.LanEventDto
import com.example.data.lansync.LanLendingRecordDto
import com.example.data.lansync.LanMemoryDto
import com.example.data.lansync.LanPersonDto
import com.example.data.lansync.LanPrivateContactDto
import com.example.data.lansync.LanRelationshipDto
import com.example.data.lansync.LanSecurityGuard
import com.example.data.lansync.LanSpaceDto
import com.example.data.lansync.LanSyncClient
import com.example.data.lansync.LanSyncCommitRequest
import com.example.data.lansync.LanSyncCommitResponse
import com.example.data.lansync.LanSyncDiffEngine
import com.example.data.lansync.LanSyncServer
import com.example.data.lansync.LanSyncSnapshot
import com.example.data.lansync.LanSyncWsEvent
import com.example.data.lansync.LanTreeDto
import com.example.data.lansync.PairingRateLimiter
import com.example.data.lansync.PreSyncBackupManager
import com.example.data.lansync.SyncDiffKind
import com.example.data.lansync.SyncEntityCategory
import com.example.data.lansync.SyncResolutionChoice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class LanSyncTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun pairingKeyGenerationAndConstantTimeVerificationWork() {
        val key = LanSecurityGuard.generatePairingKey()
        assertEquals(6, key.length)
        assertTrue(key.all { it !in "0O1I" })
        assertTrue(LanSecurityGuard.verifyPairingKey(key.lowercase(), key))
        assertTrue(LanSecurityGuard.verifyPairingKey("${key.take(3)}-${key.takeLast(3)}", key))
        assertFalse(LanSecurityGuard.verifyPairingKey("WRONG1", key))
        assertFalse(LanSecurityGuard.verifyPairingKey("", key))
    }

    @Test
    fun pairingRateLimiterLocksOutAfterFiveFailures() {
        var now = 1_000L
        val limiter = PairingRateLimiter(maxFailures = 5, lockoutMillis = 30_000L, nowProvider = { now })
        val ip = "192.168.137.42"
        repeat(4) {
            limiter.recordFailure(ip)
            assertFalse(limiter.isLockedOut(ip))
        }
        limiter.recordFailure(ip)
        assertTrue(limiter.isLockedOut(ip))
        now += 31_000L
        assertFalse(limiter.isLockedOut(ip))
    }

    @Test
    fun privateLanUrlGuardBlocksPublicAndMetadataEndpoints() {
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://192.168.137.1:8765").isSuccess)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://10.0.0.12:8765").isSuccess)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://172.16.4.5:8765").isSuccess)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://127.0.0.1:8765").isSuccess)

        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://8.8.8.8:8765").isFailure)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://example.com:8765").isFailure)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://169.254.169.254:8765").isFailure)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("http://user:pass@192.168.1.5:8765").isFailure)
        assertTrue(LanSecurityGuard.validatePrivateLanUrl("ftp://192.168.1.5:8765").isFailure)
    }

    @Test
    fun diffEngineCoversAllTenCollectionsAndDetectsIntegrityWarnings() {
        val phone = LanSyncSnapshot(
            deviceId = "phone",
            spaces = listOf(LanSpaceDto(id = "s1", ownerId = "u1", spaceName = "Family")),
            trees = listOf(LanTreeDto(id = "t1", spaceId = "s1", treeName = "Main")),
            persons = listOf(
                LanPersonDto(id = "p1", spaceId = "s1", fullName = "Arun", age = "30", version = 1),
                LanPersonDto(id = "p2", spaceId = "s1", fullName = "Phone Only")
            ),
            privateContacts = listOf(LanPrivateContactDto(personId = "p1", spaceId = "s1", phone = "12345")),
            relationships = listOf(LanRelationshipDto(id = "r1", spaceId = "s1", personAId = "p1", personBId = "p2")),
            customTemplates = listOf(LanCustomTemplateDto(id = "tpl1", spaceId = "s1", templateName = "Mentor")),
            callingNames = listOf(LanCallingNameDto(id = "cn1", spaceId = "s1", callingName = "Anna")),
            events = listOf(LanEventDto(id = "e1", spaceId = "s1", title = "Birthday")),
            memories = listOf(LanMemoryDto(id = "m1", spaceId = "s1", title = "Reunion")),
            lendingRecords = listOf(LanLendingRecordDto(id = "l1", spaceId = "s1", itemName = "Book", returned = false))
        )

        val desktop = phone.copy(
            deviceId = "desktop",
            persons = listOf(
                LanPersonDto(id = "p1", spaceId = "s1", fullName = "Arun", age = "31", version = 2),
                LanPersonDto(id = "p3", spaceId = "s1", fullName = "Desktop Only")
            ),
            privateContacts = listOf(LanPrivateContactDto(personId = "p1", spaceId = "s1", phone = "99999")),
            lendingRecords = listOf(LanLendingRecordDto(id = "l1", spaceId = "s1", itemName = "Book", returned = true))
        )

        val diffs = LanSyncDiffEngine.computeDiff(phone, desktop)
        assertEquals(5, diffs.size)
        assertTrue(diffs.any { it.category == SyncEntityCategory.PEOPLE && it.recordId == "p1" && it.kind == SyncDiffKind.MODIFIED })
        assertTrue(diffs.any { it.category == SyncEntityCategory.PEOPLE && it.recordId == "p2" && it.kind == SyncDiffKind.ONLY_ON_PHONE })
        assertTrue(diffs.any { it.category == SyncEntityCategory.PEOPLE && it.recordId == "p3" && it.kind == SyncDiffKind.ONLY_ON_DESKTOP })
        assertTrue(diffs.any { it.category == SyncEntityCategory.CONTACTS && it.kind == SyncDiffKind.MODIFIED })
        assertTrue(diffs.any { it.category == SyncEntityCategory.LENDING && it.kind == SyncDiffKind.MODIFIED })

        // Keeping desktop for p2 drops p2 while keeping relationship r1 -> integrity warning expected
        val choices = LanSyncDiffEngine.defaultResolutionsFor(diffs).toMutableMap()
        choices["${SyncEntityCategory.PEOPLE.name}:p2"] = SyncResolutionChoice.KEEP_DESKTOP
        choices["${SyncEntityCategory.LENDING.name}:l1"] = SyncResolutionChoice.KEEP_DESKTOP

        val merged = LanSyncDiffEngine.buildMergedSnapshot(phone, desktop, diffs, choices, "phone", "Pixel")
        assertTrue(merged.persons.none { it.id == "p2" })
        assertTrue(merged.persons.any { it.id == "p3" })
        assertTrue(merged.lendingRecords.first { it.id == "l1" }.returned)

        val warnings = LanSyncDiffEngine.computeIntegrityWarnings(merged)
        assertTrue(warnings.any { it.contains("relationship") })
    }

    @Test
    fun preSyncBackupManagerEncryptsAndPrunesToMaxTen() {
        val manager = PreSyncBackupManager(tempFolder.newFolder("backups"), maxBackups = 10)
        val snapshot = LanSyncSnapshot(
            deviceId = "phone",
            persons = listOf(LanPersonDto(id = "p1", spaceId = "s1", fullName = "Meena"))
        )

        var lastId = ""
        repeat(12) { idx ->
            val res = manager.createBackup(snapshot, "Backup #$idx")
            assertTrue(res.isSuccess)
            lastId = res.getOrThrow().id
        }

        val list = manager.listBackups()
        assertEquals(10, list.size)

        val loaded = manager.loadBackup(lastId)
        assertTrue(loaded.isSuccess)
        assertEquals("Meena", loaded.getOrThrow().persons.single().fullName)
    }

    @Test
    fun loopbackServerAndClientRoundTripHttpAndWebSocket() = runBlocking {
        val pairingKey = LanSecurityGuard.generatePairingKey()
        val storedSnapshot = AtomicReference(
            LanSyncSnapshot(
                deviceId = "srv",
                deviceName = "Test Host",
                persons = listOf(LanPersonDto(id = "p1", spaceId = "s1", fullName = "Kavya"))
            )
        )
        val committedLatch = CountDownLatch(1)
        val wsCommitEventLatch = CountDownLatch(1)

        val server = LanSyncServer(
            port = 0, // ephemeral free port
            deviceIdProvider = { "srv" },
            deviceNameProvider = { "Test Host" },
            pairingKeyProvider = { pairingKey },
            lastSyncMillisProvider = { 0L },
            snapshotProvider = { storedSnapshot.get() },
            onCommitReceived = { req ->
                storedSnapshot.set(req.snapshot)
                committedLatch.countDown()
                Result.success(
                    LanSyncCommitResponse(
                        accepted = true,
                        syncId = req.syncId,
                        appliedCount = req.snapshot.totalRecordCount,
                        backupId = "bkp_test"
                    )
                )
            }
        )

        val port = server.start().getOrThrow()
        val baseUrl = "http://127.0.0.1:$port"
        val client = LanSyncClient()

        try {
            // 1. Unauthenticated status check
            val status = client.checkStatus(baseUrl).getOrThrow()
            assertEquals("Relate-Me", status.app)
            assertEquals("/ws/host-sync", status.wsPath)

            // 2. Wrong pairing key must fail (401)
            val badPair = client.pair(baseUrl, "WRONG1", "cli", "Test Client")
            assertTrue(badPair.isFailure)
            assertTrue(badPair.exceptionOrNull()?.message?.contains("401") == true)

            // 3. Valid pairing succeeds (case-insensitive)
            val okPair = client.pair(baseUrl, pairingKey.lowercase(), "cli", "Test Client").getOrThrow()
            assertTrue(okPair.paired)

            // 4. WebSocket live channel connects and receives sync_committed broadcast
            val wsHelloLatch = CountDownLatch(1)
            client.connectWebSocket(
                baseUrl = baseUrl,
                pairingKey = pairingKey,
                onConnected = {},
                onEvent = { evt: LanSyncWsEvent ->
                    if (evt.type == "hello") wsHelloLatch.countDown()
                    if (evt.type == "sync_committed") wsCommitEventLatch.countDown()
                },
                onDisconnected = {}
            )
            assertTrue("WebSocket hello timed out", wsHelloLatch.await(3, TimeUnit.SECONDS))

            // 5. Fetch snapshot
            val fetched = client.fetchSnapshot(baseUrl, pairingKey).getOrThrow()
            assertEquals("Kavya", fetched.persons.single().fullName)

            // 6. Push commit
            val updated = fetched.copy(
                persons = fetched.persons + LanPersonDto(id = "p2", spaceId = "s1", fullName = "Vikram")
            )
            val commitResp = client.pushCommit(
                baseUrl = baseUrl,
                pairingKey = pairingKey,
                commitRequest = LanSyncCommitRequest(
                    syncId = "sync_01",
                    sourceDeviceId = "cli",
                    sourceDeviceName = "Test Client",
                    snapshot = updated
                )
            ).getOrThrow()
            assertTrue(commitResp.accepted)
            assertNotNull(commitResp.backupId)
            assertTrue("Server commit handler not invoked", committedLatch.await(3, TimeUnit.SECONDS))
            assertTrue("WS sync_committed event not received", wsCommitEventLatch.await(3, TimeUnit.SECONDS))
            assertEquals(2, storedSnapshot.get().persons.size)
        } finally {
            client.disconnectWebSocket()
            server.stop()
        }
    }
}
