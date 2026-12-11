package com.example

import com.example.core.LifeOSFormatters
import com.example.data.ai.LifeOSAiService
import com.example.data.model.LifeOSConstants
import com.example.data.model.UserProfile
import com.example.data.repository.FinanceGoalsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LifeOSUnitTest {

    @Test
    fun currencyFormattingDefaultsToIndianRupeeSymbol() {
        val inr = LifeOSFormatters.formatCurrency(12500.0, "INR")
        assertTrue("Expected INR symbol in $inr", inr.contains("₹"))

        val usd = LifeOSFormatters.formatCurrency(42.5, "USD")
        assertTrue("Expected USD symbol in $usd", usd.contains("$"))
    }

    @Test
    fun habitDailyStreakCalculatesConsecutiveDatesAccurately() {
        val consecutive = listOf("2026-12-08", "2026-12-09", "2026-12-10")
        assertEquals(3, FinanceGoalsRepository.calculateDailyStreak(consecutive))

        val withGap = listOf("2026-12-05", "2026-12-09", "2026-12-10")
        assertEquals(2, FinanceGoalsRepository.calculateDailyStreak(withGap))

        val unsorted = listOf("2026-12-10", "2026-12-08", "2026-12-09")
        assertEquals(3, FinanceGoalsRepository.calculateDailyStreak(unsorted))

        assertEquals(0, FinanceGoalsRepository.calculateDailyStreak(emptyList()))
    }

    @Test
    fun aiTriggerMillisProducesFutureTimestampForPositiveDays() {
        val now = System.currentTimeMillis()
        val tomorrow = LifeOSAiService.computeTriggerMillis(
            daysFromNow = 1,
            hourOfDay = 9,
            minuteOfHour = 30
        )
        assertTrue("Expected tomorrow trigger ($tomorrow) > now ($now)", tomorrow > now)
    }

    @Test
    fun defaultUserProfileUsesIndiaDefaults() {
        val profile = UserProfile()
        assertEquals("INR", profile.currency)
        assertEquals("English", profile.language)
        assertEquals("Asia/Kolkata", profile.timeZone)
        assertEquals("SYSTEM", profile.themeMode)
        assertTrue(LifeOSConstants.EXPENSE_CATEGORIES.contains("Food"))
        assertTrue(LifeOSConstants.EXPENSE_CATEGORIES.contains("Bills"))
        assertTrue(LifeOSConstants.VAULT_CATEGORIES.contains("Identity"))
    }
}
