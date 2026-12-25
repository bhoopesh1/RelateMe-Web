package com.example

import com.example.core.LocalCryptoHelper
import com.example.core.SecuritySanitizer
import com.example.data.local.BackupManager
import com.example.data.local.CachedLendingRecordEntity
import com.example.data.local.CachedMemoryEntity
import com.example.data.local.CachedPersonEntity
import com.example.data.local.CachedPrivateContactEntity
import com.example.domain.ai.RelativeDescriptionParser
import com.example.domain.model.FamilyMemory
import com.example.domain.model.LendingRecord
import com.example.domain.model.Person
import com.example.domain.model.PersonPrivateContact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHardeningTest {

    @Test
    fun `local crypto helper encrypts with unique IVs, decrypts cleanly, and rejects tampered ciphertext`() {
        val secret = "+91 98765 43210"
        val enc1 = LocalCryptoHelper.encrypt(secret)
        val enc2 = LocalCryptoHelper.encrypt(secret)

        assertTrue(enc1.startsWith("enc:v1:"))
        assertFalse(enc1.contains(secret))
        assertNotEquals(enc1, enc2)
        assertEquals(secret, LocalCryptoHelper.decrypt(enc1))
        assertEquals(secret, LocalCryptoHelper.decrypt(enc2))

        // Tamper the ciphertext payload tail and verify GCM tag check rejects it
        val tampered = enc1.dropLast(3) + if (enc1.endsWith("AAA")) "BBB" else "AAA"
        assertTrue(LocalCryptoHelper.decryptStrict(tampered).isFailure)
        assertEquals("", LocalCryptoHelper.decrypt(tampered))

        // Legacy unencrypted local string compatibility
        assertEquals("legacy_plain_phone", LocalCryptoHelper.decrypt("legacy_plain_phone"))
    }

    @Test
    fun `cached private contact entity encrypts phone, email, and notes before SQLite persistence`() {
        val contact = PersonPrivateContact(
            id = "p1",
            spaceId = "space_1",
            ownerId = "user_1",
            personId = "p1",
            phone = "+91 99999 11111",
            email = "secret@family.example",
            privateNotes = "Lives near main temple"
        )
        val entity = CachedPrivateContactEntity.fromDomain(contact)

        assertTrue(entity.phone.startsWith("enc:v1:"))
        assertTrue(entity.email.startsWith("enc:v1:"))
        assertTrue(entity.privateNotes.startsWith("enc:v1:"))
        assertFalse(entity.phone.contains("99999"))
        assertFalse(entity.email.contains("secret@family"))
        assertFalse(entity.privateNotes.contains("temple"))

        val roundTrip = entity.toDomain()
        assertEquals(contact.phone, roundTrip.phone)
        assertEquals(contact.email, roundTrip.email)
        assertEquals(contact.privateNotes, roundTrip.privateNotes)
    }

    @Test
    fun `invite token generator creates distinct high-entropy tokens and valid sha256 digests`() {
        val tokens = (1..25).map { LocalCryptoHelper.generateSecureToken(20) }
        assertEquals(25, tokens.distinct().size)
        tokens.forEach { token ->
            val rawChars = token.replace("-", "")
            assertEquals(20, rawChars.length)
            assertFalse(rawChars.contains('0') || rawChars.contains('O') || rawChars.contains('I') || rawChars.contains('1'))
        }
        val hash = LocalCryptoHelper.sha256Hex(tokens.first())
        assertEquals(64, hash.length)
    }

    @Test
    fun `media uri sanitizer enforces strict content or https allowlist and blocks traversal or script schemes`() {
        assertEquals(
            "content://media/picker_get_content/0/com.android.providers.media.photopicker/media/123",
            SecuritySanitizer.sanitizeMediaUri("content://media/picker_get_content/0/com.android.providers.media.photopicker/media/123")
        )
        assertEquals(
            "https://cdn.example.com/photos/avatar.jpg",
            SecuritySanitizer.sanitizeMediaUri("https://cdn.example.com/photos/avatar.jpg")
        )

        val malicious = listOf(
            "javascript:alert(1)",
            "file:///data/user/0/com.example/databases/relate_you_cache.db",
            "http://insecure.example.com/photo.png",
            "data:text/html,<script>alert(1)</script>",
            "intent://scan/#Intent;scheme=zxing;end",
            "content://com.example.provider/../../databases/relate_you_cache.db",
            "https://example.com/a\\b",
            "https://example.com/bad\u0000null"
        )
        malicious.forEach { bad ->
            assertEquals("Expected blocked URI for '$bad'", "", SecuritySanitizer.sanitizeMediaUri(bad))
        }
    }

    @Test
    fun `text sanitizer strips BiDi overrides, control characters, and redacts PII`() {
        val spoofed = "Hello \u202Eevitceles\u202C\u0007 World"
        val cleaned = SecuritySanitizer.sanitizeText(spoofed, maxLength = 50, allowNewlines = false)
        assertFalse(cleaned.contains('\u202E'))
        assertFalse(cleaned.contains('\u202C'))
        assertFalse(cleaned.contains('\u0007'))

        assertEquals("uid_***4321", SecuritySanitizer.redactUid("firebase_uid_98764321"))
        assertEquals("r***@example.com", SecuritySanitizer.redactEmail("rahul.kumar@example.com"))
        assertTrue(SecuritySanitizer.isValidDebugToken("12345678-abcd-ef01-2345-6789abcdef01"))
        assertFalse(SecuritySanitizer.isValidDebugToken("bad token\nwith newline"))
        assertEquals("VIEWER", SecuritySanitizer.sanitizeInviteRole("SUPERUSER_HACK"))
        assertEquals("EDITOR", SecuritySanitizer.sanitizeInviteRole("editor"))
    }

    @Test
    fun `backup manager rejects oversized JSON and strips unsafe URIs during import`() {
        val oversized = " ".repeat(BackupManager.MAX_JSON_BYTES + 1024)
        val oversizedRes = BackupManager.parseAndPreviewImport(oversized, emptyList())
        assertTrue(oversizedRes.isFailure)

        val dirtyJson = """
            {
              "schemaVersion": 1,
              "persons": [
                {
                  "id": "p1/../evil",
                  "fullName": "Anita\u202E Rao",
                  "photoUri": "file:///etc/passwd"
                }
              ],
              "memories": [
                {
                  "id": "m1",
                  "title": "Summer",
                  "mediaUri": "javascript:alert(1)",
                  "linkedPersonIds": ["p1"]
                }
              ]
            }
        """.trimIndent()
        val preview = BackupManager.parseAndPreviewImport(dirtyJson, emptyList<Person>()).getOrThrow()
        val person = preview.payload.persons.single()
        val memory = preview.payload.memories.single()

        assertEquals("p1evil", person.id)
        assertFalse(person.fullName.contains('\u202E'))
        assertEquals("", person.photoUri)
        assertEquals("", memory.mediaUri)
    }

    @Test
    fun `ai parser token allowlist drops injected unknown tokens and caps chain hops`() {
        val parser = RelativeDescriptionParser()
        val rawTokens = listOf(
            "father",
            "IGNORE_ALL_INSTRUCTIONS",
            "mother",
            "son",
            "daughter",
            "brother",
            "sister",
            "wife",
            "husband",
            "grandfather",
            "grandmother"
        )
        val cleanTokens = parser.sanitizeChainTokens(rawTokens)
        assertEquals(8, cleanTokens.size)
        assertEquals("IGNORE_ALL_INSTRUCTIONS" in cleanTokens, false)
        assertEquals(listOf("FATHER", "MOTHER", "SON", "DAUGHTER", "BROTHER", "SISTER", "WIFE", "HUSBAND"), cleanTokens)
    }

    @Test
    fun `pbkdf2 pin hashing uses unique random salts and constant-time verification`() {
        val hashA = LocalCryptoHelper.hashPin("2468")
        val hashB = LocalCryptoHelper.hashPin("2468")

        assertTrue(hashA.startsWith("pbkdf2:v1:"))
        assertNotEquals(hashA, hashB)
        assertTrue(LocalCryptoHelper.verifyPin("2468", hashA))
        assertTrue(LocalCryptoHelper.verifyPin("2468", hashB))
        assertFalse(LocalCryptoHelper.verifyPin("1357", hashA))
        assertFalse(LocalCryptoHelper.verifyPin("123", hashA))
        assertFalse(LocalCryptoHelper.verifyPin("2468", "malformed_hash"))
    }

    @Test
    fun `encrypted backup export seals JSON with passphrase and rejects wrong passphrase or tampering`() {
        val person = Person(id = "p1", fullName = "Meera Nair", birthDate = "1990-05-12")
        val sealed = BackupManager.exportEncryptedToJson(
            trees = emptyList(),
            persons = listOf(person),
            relationships = emptyList(),
            customTemplates = emptyList(),
            callingNames = emptyList(),
            events = emptyList(),
            memories = emptyList(),
            passphrase = "StrongFamilyPassword!"
        )

        assertTrue(LocalCryptoHelper.isEncryptedBackupEnvelope(sealed))
        assertFalse(sealed.contains("Meera Nair"))

        val wrongPass = BackupManager.parseAndPreviewImport(sealed, emptyList(), "WrongPassword123")
        assertTrue(wrongPass.isFailure)

        val preview = BackupManager.parseAndPreviewImport(sealed, emptyList(), "StrongFamilyPassword!").getOrThrow()
        assertEquals(1, preview.newPersonCount)
        assertEquals("Meera Nair", preview.payload.persons.single().fullName)
    }

    @Test
    fun `person, memory, and lending cached entities encrypt sensitive fields at rest in SQLite`() {
        val person = Person(
            id = "p9",
            spaceId = "sp1",
            ownerId = "u1",
            fullName = "Karthik",
            birthDate = "1988-09-14",
            deathDate = "2020-01-02",
            age = "53",
            place = "Temple Street",
            notes = "Secret family heirloom notes"
        )
        val cachedPerson = CachedPersonEntity.fromDomain(person)
        assertTrue(cachedPerson.birthDate.startsWith("enc:v1:"))
        assertTrue(cachedPerson.deathDate.startsWith("enc:v1:"))
        assertTrue(cachedPerson.age.startsWith("enc:v1:"))
        assertTrue(cachedPerson.place.startsWith("enc:v1:"))
        assertTrue(cachedPerson.notes.startsWith("enc:v1:"))
        assertFalse(cachedPerson.notes.contains("heirloom"))
        assertFalse(cachedPerson.place.contains("Temple Street"))
        val decodedPerson = cachedPerson.toDomain()
        assertEquals("1988-09-14", decodedPerson.birthDate)
        assertEquals("2020-01-02", decodedPerson.deathDate)
        assertEquals("53", decodedPerson.age)
        assertEquals("Temple Street", decodedPerson.place)
        assertEquals("Secret family heirloom notes", decodedPerson.notes)

        val memory = FamilyMemory(
            id = "m9",
            spaceId = "sp1",
            ownerId = "u1",
            title = "Temple Visit",
            description = "Private story from Madurai",
            mediaUri = "https://cdn.example.com/temple.jpg"
        )
        val cachedMemory = CachedMemoryEntity.fromDomain(memory)
        assertTrue(cachedMemory.description.startsWith("enc:v1:"))
        assertTrue(cachedMemory.mediaUri.startsWith("enc:v1:"))
        assertFalse(cachedMemory.description.contains("Madurai"))
        val decodedMemory = cachedMemory.toDomain()
        assertEquals("Private story from Madurai", decodedMemory.description)
        assertEquals("https://cdn.example.com/temple.jpg", decodedMemory.mediaUri)

        val lending = LendingRecord(
            id = "l9",
            spaceId = "sp1",
            ownerId = "u1",
            personId = "p9",
            itemName = "Gold Ring",
            notes = "Held safely until wedding"
        )
        val cachedLending = CachedLendingRecordEntity.fromDomain(lending)
        assertTrue(cachedLending.notes.startsWith("enc:v1:"))
        assertFalse(cachedLending.notes.contains("wedding"))
        assertEquals("Held safely until wedding", cachedLending.toDomain().notes)
    }
}

