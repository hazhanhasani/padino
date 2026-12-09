package ir.padino.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertEquals

@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @Test
    fun appIdIsPadino() {
        assertEquals("ir.padino.app", BuildConfig.APPLICATION_ID)
    }
}
