package dev.bhargav.tiffin

import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone
import java.util.Calendar

class PlanRulesTest {
    @Test fun firstAndSecondLaunchAreQuiet() {
        assertFalse(PlanRules.showOnLaunch(1, false, false))
        assertFalse(PlanRules.showOnLaunch(2, false, false))
    }

    @Test fun thirdLaunchAndRecoveryWhenPromptWasNotCommitted() {
        assertTrue(PlanRules.showOnLaunch(3, false, false))
        assertTrue(PlanRules.showOnLaunch(4, false, false))
    }

    @Test fun anAlreadyShownAutomaticPromptDoesNotRepeat() {
        assertFalse(PlanRules.showOnLaunch(4, false, true))
    }

    @Test fun paidAlwaysSuppressesTheAutomaticPrompt() {
        for (launch in 1..8) assertFalse(PlanRules.showOnLaunch(launch, true, false))
    }

    @Test fun nextChargeIsExactlyTwentyFourHoursLaterAndNamesLocalDate() {
        val utc = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(utc).apply { clear(); set(2026, Calendar.DECEMBER, 31, 23, 52) }.timeInMillis
        assertEquals(86_400_000L, PlanRules.renewalAt(now) - now)
        assertTrue(PlanRules.renewalLabel(now, utc).contains("1 January 2027"))
    }
}

