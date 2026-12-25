package com.example

import com.example.data.repository.FamilyRepository
import com.example.data.repository.LocalAppPreferences
import org.junit.Assert.*
import org.junit.Test

/**
 * Local JVM unit tests for core utilities and Guest Mode state contracts.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun guestUidHelper_identifiesGuestSessionOnly() {
    assertTrue(FamilyRepository.isGuestUid(FamilyRepository.GUEST_UID))
    assertFalse(FamilyRepository.isGuestUid("google_uid_12345"))
    assertFalse(FamilyRepository.isGuestUid(""))
  }

  @Test
  fun localAppPreferences_guestModeDisabledByDefault() {
    val prefs = LocalAppPreferences()
    assertFalse(prefs.guestModeEnabled)
  }
}
