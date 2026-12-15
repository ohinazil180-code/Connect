package com.example

import com.example.data.model.CallStatus
import com.example.data.model.ChatThread
import com.example.data.model.ChatType
import com.example.data.model.PrivacyAudience
import com.example.data.model.UserAccount
import com.example.ui.theme.AppThemeMode
import com.example.ui.viewmodel.AiStreamUiState
import com.example.util.FormatUtils
import com.example.util.StreamTokenGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun formatUtils_banglaDigitsAndDurations() {
        assertEquals("02:05", FormatUtils.formatDurationMmSs(125L, useBanglaDigits = false))
        assertEquals("০২:০৫", FormatUtils.formatDurationMmSs(125L, useBanglaDigits = true))
        assertEquals("1.5 MB", FormatUtils.formatBytes((1.5 * 1024 * 1024).toLong(), useBanglaDigits = false))
    }

    @Test
    fun models_defaultsAndThreadFlags() {
        val account = UserAccount(uid = "u1", name = "Safaat")
        assertTrue(account.readReceiptsEnabled())
        assertTrue(account.onlineStatusEnabled())
        assertEquals(PrivacyAudience.EVERYONE, account.whoCanCallAudience())

        val dm = ChatThread(
            id = "dm_1",
            type = ChatType.DIRECT.key,
            participants = listOf("u1", "u2"),
            createdBy = "u1",
            acceptedBy = listOf("u1"),
            pinnedBy = listOf("u1")
        )
        assertTrue(dm.isAcceptedFor("u1"))
        assertFalse(dm.isAcceptedFor("u2"))
        assertTrue(dm.isPinnedFor("u1"))
        assertFalse(dm.isArchivedFor("u1"))
    }

    @Test
    fun themeModeAndSignalingEnums_mapCorrectly() {
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("dark"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromKey("light"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromKey(null))

        assertEquals(CallStatus.RINGING, CallStatus.fromKey("ringing"))
        assertEquals(CallStatus.ACTIVE, CallStatus.fromKey("active"))
        assertEquals(CallStatus.DECLINED, CallStatus.fromKey("declined"))

        val errState = AiStreamUiState.Error("Timeout")
        assertEquals("Timeout", errState.message)
    }

    @Test
    fun streamTokenGenerator_createsValidThreePartJwt() {
        val token = StreamTokenGenerator.createUserToken(
            userId = "user_123",
            appSecret = "test_secret_key_for_hmac",
            issuedAtEpochSec = 1_700_000_000L
        )
        val parts = token.split(".")
        assertEquals(3, parts.size)
        assertTrue(parts.all { it.isNotBlank() && !it.contains('=') && !it.contains('+') && !it.contains('/') })
    }
}
