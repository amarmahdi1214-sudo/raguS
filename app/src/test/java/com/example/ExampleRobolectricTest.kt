package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app and firebase config strings from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val webClientId = context.getString(R.string.default_web_client_id)
        val databaseId = context.getString(R.string.firestore_database_id)

        assertEquals("GlucoTrack", appName)
        assertTrue(webClientId.isNotBlank())
        assertTrue(databaseId.isNotBlank())
    }
}
