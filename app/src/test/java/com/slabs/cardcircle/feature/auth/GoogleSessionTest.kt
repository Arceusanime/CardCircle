package com.slabs.cardcircle.feature.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSessionTest {
    @Test fun requiresGoogleProvider() {
        assertFalse(hasGoogleSession(false, emptyList()))
        assertFalse(hasGoogleSession(false, listOf("password")))
    }

    @Test fun rejectsAnonymousSessions() {
        assertFalse(hasGoogleSession(true, listOf("google.com")))
    }

    @Test fun acceptsGoogleProvider() {
        assertTrue(hasGoogleSession(false, listOf("firebase", "google.com")))
    }
}
