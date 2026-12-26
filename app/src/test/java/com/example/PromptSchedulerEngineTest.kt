package com.example

import com.example.data.AvailableUpdateInfo
import com.example.data.EngagementState
import com.example.data.PromptOpportunity
import com.example.data.PromptSchedulerEngine
import com.example.data.SuggestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PromptSchedulerEngineTest {

    private val now = 1_800_000_000_000L
    private val day = PromptSchedulerEngine.DAY_MS

    private fun matureState(
        firstSeenDaysAgo: Long = 10L,
        opens: Int = 6,
        checks: Int = 10,
        positives: Int = 4
    ): EngagementState = EngagementState(
        firstSeenMs = now - firstSeenDaysAgo * day,
        appOpenCount = opens,
        completedChecksCount = checks,
        calmPositiveActionsCount = positives
    )

    @Test
    fun appStartNeverTriggersAnyPopup() {
        val state = matureState()
        val update = AvailableUpdateInfo(
            isUpdateAvailable = true,
            availableVersionCode = 99,
            stalenessDays = 10,
            isImmediateRecommended = true
        )
        val decision = PromptSchedulerEngine.evaluate(
            state = state,
            opportunity = PromptOpportunity.APP_START,
            availableUpdate = update,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertNull("APP_START must never trigger popups", decision)
    }

    @Test
    fun sessionCapAndBusyStatesBlockAllPopups() {
        val state = matureState()
        assertNull(
            PromptSchedulerEngine.evaluate(
                state = state,
                opportunity = PromptOpportunity.CALM_HOME_RETURN,
                availableUpdate = null,
                shownInCurrentSession = true,
                isOnboardingOrBusy = false,
                nowMs = now
            )
        )
        assertNull(
            PromptSchedulerEngine.evaluate(
                state = state,
                opportunity = PromptOpportunity.POST_QUIZ_COMPLETION,
                availableUpdate = null,
                shownInCurrentSession = false,
                isOnboardingOrBusy = true,
                nowMs = now
            )
        )
    }

    @Test
    fun globalCooldownPreventsBackToBackDifferentPopups() {
        val recentlyPrompted = matureState().copy(
            lastAnyPromptShownMs = now - 5L * day,
            rateShowCount = 1,
            lastRateShownMs = now - 5L * day,
            rateAccepted = true // Even if rated, Share cannot appear within 14d
        )
        val blocked = PromptSchedulerEngine.evaluate(
            state = recentlyPrompted,
            opportunity = PromptOpportunity.POST_QUIZ_COMPLETION,
            availableUpdate = null,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertNull(blocked)

        val afterGlobalCooldown = recentlyPrompted.copy(
            lastAnyPromptShownMs = now - 15L * day,
            lastRateShownMs = now - 15L * day
        )
        val allowed = PromptSchedulerEngine.evaluate(
            state = afterGlobalCooldown,
            opportunity = PromptOpportunity.POST_FAMILY_HELP,
            availableUpdate = null,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertEquals(SuggestionType.SHARE_APP, allowed?.type)
    }

    @Test
    fun negativeFrictionCooldownSuppressesRateAndShareFor24Hours() {
        val afterRedScare = matureState().copy(
            lastNegativeFrictionMs = now - (2L * 60L * 60L * 1000L) // 2 hours ago
        )
        val suppressed = PromptSchedulerEngine.evaluate(
            state = afterRedScare,
            opportunity = PromptOpportunity.CALM_HOME_RETURN,
            availableUpdate = null,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertNull(suppressed)

        val afterCooldown = matureState().copy(
            lastNegativeFrictionMs = now - (25L * 60L * 60L * 1000L) // 25 hours ago
        )
        val allowed = PromptSchedulerEngine.evaluate(
            state = afterCooldown,
            opportunity = PromptOpportunity.CALM_HOME_RETURN,
            availableUpdate = null,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertEquals(SuggestionType.RATE_APP, allowed?.type)
    }

    @Test
    fun rateAppRequiresMinimumUsageAndRespectsCapsAndSnooze() {
        // Brand new user should never be prompted
        val newUser = EngagementState(
            firstSeenMs = now - 1L * day,
            appOpenCount = 2,
            completedChecksCount = 3,
            calmPositiveActionsCount = 2
        )
        assertNull(
            PromptSchedulerEngine.evaluate(
                state = newUser,
                opportunity = PromptOpportunity.CALM_HOME_RETURN,
                availableUpdate = null,
                shownInCurrentSession = false,
                isOnboardingOrBusy = false,
                nowMs = now
            )
        )

        // Snoozed 20 days ago -> still within 30-day rate cooldown
        val snoozedRate = matureState().copy(
            rateShowCount = 1,
            lastAnyPromptShownMs = now - 20L * day,
            lastRateShownMs = now - 20L * day
        )
        val decisionDuringRateSnooze = PromptSchedulerEngine.evaluate(
            state = snoozedRate,
            opportunity = PromptOpportunity.CALM_HOME_RETURN,
            availableUpdate = null,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        // Rate is blocked by 30-day rate snooze, though Share could be considered since 14d global elapsed
        assertEquals(SuggestionType.SHARE_APP, decisionDuringRateSnooze?.type)

        // Never ask again + max lifetime cap
        val optedOutBoth = matureState().copy(
            rateNeverAskAgain = true,
            shareNeverAskAgain = true
        )
        assertNull(
            PromptSchedulerEngine.evaluate(
                state = optedOutBoth,
                opportunity = PromptOpportunity.POST_QUIZ_COMPLETION,
                availableUpdate = null,
                shownInCurrentSession = false,
                isOnboardingOrBusy = false,
                nowMs = now
            )
        )

        val maxedRate = matureState().copy(
            rateShowCount = PromptSchedulerEngine.MAX_LIFETIME_RATE_PROMPTS,
            lastRateShownMs = now - 60L * day,
            lastAnyPromptShownMs = now - 60L * day,
            shareShowCount = PromptSchedulerEngine.MAX_LIFETIME_SHARE_PROMPTS,
            lastShareShownMs = now - 60L * day
        )
        assertNull(
            PromptSchedulerEngine.evaluate(
                state = maxedRate,
                opportunity = PromptOpportunity.CALM_HOME_RETURN,
                availableUpdate = null,
                shownInCurrentSession = false,
                isOnboardingOrBusy = false,
                nowMs = now
            )
        )
    }

    @Test
    fun updateSuggestionPrioritizesAvailableUpdateAndRespectsVersionOptOut() {
        val state = matureState()
        val update = AvailableUpdateInfo(
            isUpdateAvailable = true,
            availableVersionCode = 12,
            stalenessDays = 4
        )
        val decision = PromptSchedulerEngine.evaluate(
            state = state,
            opportunity = PromptOpportunity.CALM_HOME_RETURN,
            availableUpdate = update,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertNotNull(decision)
        assertEquals(SuggestionType.UPDATE, decision?.type)

        // Opting out of version 12 skips v12 update, falls back to eligible Rate App
        val optedOutUpdate = state.copy(updateOptOutVersionCode = 12)
        val fallbackDecision = PromptSchedulerEngine.evaluate(
            state = optedOutUpdate,
            opportunity = PromptOpportunity.CALM_HOME_RETURN,
            availableUpdate = update,
            shownInCurrentSession = false,
            isOnboardingOrBusy = false,
            nowMs = now
        )
        assertEquals(SuggestionType.RATE_APP, fallbackDecision?.type)
    }
}
