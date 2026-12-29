package com.slabs.cardcircle

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.auth.FirebaseAuth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirebaseInitializationTest {
    @Test
    fun sharedFirestoreClientDoesNotUseDiskCache() {
        assertTrue(FirebaseFirestore.getInstance().firestoreSettings.cacheSettings is MemoryCacheSettings)
    }
    @Test
    fun googleSignInUsesGeneratedWebClient() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val clientId = context.getString(R.string.default_web_client_id)
        assertTrue(clientId.endsWith(".apps.googleusercontent.com"))
        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        assertEquals(clientId, option.serverClientId)
    }

    @Test
    fun defaultAppAndAuthUseCardCircleProject() {
        val app = FirebaseApp.getInstance()
        assertEquals("cardcircle-8ab81", app.options.projectId)
        assertSame(app, FirebaseAuth.getInstance().app)
    }
}
