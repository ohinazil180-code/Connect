package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.MediaUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and qr generator work`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SaFFAtChAt", appName)

        val qr = MediaUtils.generateQrBitmap("saffatchat://user/safaat", 128)
        assertNotNull(qr)
        assertEquals(128, qr?.width)
    }
}
