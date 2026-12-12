package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionPreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Quiz Master`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Quiz Master", appName)
    }

    @Test
    fun `base url normalization handles host and custom paths`() {
        assertEquals(
            "http://10.0.2.2:8000/api",
            SessionPreferences.normalizeBaseUrl("http://10.0.2.2:8000")
        )
        assertEquals(
            "https://quiz.example.com/api",
            SessionPreferences.normalizeBaseUrl("https://quiz.example.com/api/")
        )
        assertEquals(
            "https://quiz.example.com/v2/api",
            SessionPreferences.normalizeBaseUrl("https://quiz.example.com/v2/api")
        )
    }
}
