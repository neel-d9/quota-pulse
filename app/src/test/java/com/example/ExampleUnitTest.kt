package com.example

import com.example.data.local.AddonBucketEntity
import com.example.data.local.UsageLedgerEntity
import com.example.data.local.UserPlanEntity
import com.example.data.model.BucketType
import com.example.data.model.Carrier
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode
import com.example.data.repository.QuotaRepository
import com.example.domain.StackedQuotaCalculator
import com.example.telemetry.LiveRadioState
import com.example.telemetry.RadioGeneration
import com.example.telemetry.RadioGenerationTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ExampleUnitTest {

    @Test
    fun stackedQuota_drainsBaseThenBonusThenEarliestExpiringBooster() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 8, 14, 0, 0)
        }.timeInMillis

        val plan = UserPlanEntity(
            id = 1,
            carrier = Carrier.JIO.name,
            planName = "Jio True 5G",
            priceInr = 349,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            quotaMb = 2048.0,
            validityDays = 28,
            startDateEpochMs = now - TimeUnit.DAYS.toMillis(5),
            endDateEpochMs = now + TimeUnit.DAYS.toMillis(23),
            rolloverMode = RolloverMode.NONE.name
        )

        val bonus = AddonBucketEntity(
            id = 10,
            planId = 1,
            title = "Bonus 1 GB",
            bucketType = BucketType.BONUS_FREEBIE.name,
            totalMb = 1024.0,
            expiresAtEpochMs = now + TimeUnit.DAYS.toMillis(15)
        )
        val boosterShort = AddonBucketEntity(
            id = 11,
            planId = 1,
            title = "₹19 1 GB Booster",
            bucketType = BucketType.TOPUP_BOOSTER.name,
            totalMb = 1024.0,
            expiresAtEpochMs = now + TimeUnit.DAYS.toMillis(1)
        )
        val boosterLong = AddonBucketEntity(
            id = 12,
            planId = 1,
            title = "₹69 6 GB Booster",
            bucketType = BucketType.TOPUP_BOOSTER.name,
            totalMb = 6144.0,
            expiresAtEpochMs = now + TimeUnit.DAYS.toMillis(7)
        )

        val todayKey = QuotaRepository.todayDateKey(now)
        val ledger = UsageLedgerEntity(
            planId = 1,
            dateKey = todayKey,
            measuredMobileMb = 3584.0,
            fourGMeteredMb = 3584.0
        )

        val snapshot = StackedQuotaCalculator.calculate(
            plan = plan,
            buckets = listOf(boosterLong, boosterShort, bonus),
            ledgers = listOf(ledger),
            nowEpochMs = now
        )

        assertEquals(0.0, snapshot.baseRemainingMb, 0.1)
        assertEquals(0.0, snapshot.bonusRemainingMb, 0.1)
        assertEquals(512.0 + 6144.0, snapshot.boosterRemainingMb, 0.1)
        assertEquals(100, snapshot.dailyPercentUsed)
    }

    @Test
    fun fiveGVerificationMode_requiresActiveNrCellSignalOnNsaWhenNrCellVerified() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 8, 16, 0, 0)
        }.timeInMillis

        val airtelPlan = UserPlanEntity(
            id = 2,
            carrier = Carrier.AIRTEL.name,
            planName = "Airtel 5G Hero",
            priceInr = 379,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            quotaMb = 2048.0,
            validityDays = 28,
            startDateEpochMs = now - TimeUnit.DAYS.toMillis(2),
            endDateEpochMs = now + TimeUnit.DAYS.toMillis(26),
            supports5gUnlimited = true,
            fiveGVerificationMode = FiveGVerificationMode.NR_CELL_VERIFIED.name
        )

        val todayKey = QuotaRepository.todayDateKey(now)
        val ledger = UsageLedgerEntity(
            planId = 2,
            dateKey = todayKey,
            measuredMobileMb = 12_788.0,
            fourGMeteredMb = 500.0,
            fiveGUnmeteredMb = 12_288.0
        )

        // 1. 5G NSA status icon shown, BUT no active NR cell signal attached (false 5G icon on LTE anchor!)
        val idleNsaIconOnly = LiveRadioState(
            generation = RadioGeneration.FIVE_G_NSA,
            isCellularActive = true,
            hasActiveNrCellSignal = false,
            hasPhoneStatePermission = true
        )
        assertFalse(
            RadioGenerationTracker.isCurrentRadioUnlimited5g(
                state = idleNsaIconOnly,
                planSupports5gUnlimited = true,
                verificationMode = FiveGVerificationMode.NR_CELL_VERIFIED,
                manual5gOverride = false
            )
        )
        assertEquals("5G Idle · 4G", idleNsaIconOnly.conciseStatusLabel(FiveGVerificationMode.NR_CELL_VERIFIED))

        // 2. Active NR cell signal attached -> verified Unlimited 5G!
        val activeNrNsa = idleNsaIconOnly.copy(hasActiveNrCellSignal = true, nrSignalDbm = -92)
        assertTrue(
            RadioGenerationTracker.isCurrentRadioUnlimited5g(
                state = activeNrNsa,
                planSupports5gUnlimited = true,
                verificationMode = FiveGVerificationMode.NR_CELL_VERIFIED,
                manual5gOverride = false
            )
        )
        assertEquals("5G NR", activeNrNsa.conciseStatusLabel(FiveGVerificationMode.NR_CELL_VERIFIED))

        // 3. STRICT_SA_ONLY rejects NSA even with NR signal, accepts SA
        assertFalse(
            RadioGenerationTracker.isCurrentRadioUnlimited5g(
                state = activeNrNsa,
                planSupports5gUnlimited = true,
                verificationMode = FiveGVerificationMode.STRICT_SA_ONLY,
                manual5gOverride = false
            )
        )
        val activeSa = LiveRadioState(
            generation = RadioGeneration.FIVE_G_SA,
            isCellularActive = true,
            hasActiveNrCellSignal = true,
            hasPhoneStatePermission = true
        )
        assertTrue(
            RadioGenerationTracker.isCurrentRadioUnlimited5g(
                state = activeSa,
                planSupports5gUnlimited = true,
                verificationMode = FiveGVerificationMode.STRICT_SA_ONLY,
                manual5gOverride = false
            )
        )

        // 4. Snapshot excludes 5G Unlimited traffic from 4G base cap
        val snapshot = StackedQuotaCalculator.calculate(
            plan = airtelPlan,
            buckets = emptyList(),
            ledgers = listOf(ledger),
            liveRadioState = activeNrNsa,
            nowEpochMs = now
        )
        assertTrue(snapshot.isFiveGUnlimitedActiveNow)
        assertEquals(1548.0, snapshot.baseRemainingMb, 0.1)
        assertEquals(500.0, snapshot.fourGMeteredTodayMb, 0.1)
        assertEquals(12_288.0, snapshot.fiveGUnmeteredTodayMb, 0.1)
    }

    @Test
    fun freeWindowDetection_handlesStandardAndWraparoundHours() {
        assertTrue(StackedQuotaCalculator.isWithinHourWindow(currentHour = 2, startHour = 0, endHour = 6))
        assertFalse(StackedQuotaCalculator.isWithinHourWindow(currentHour = 6, startHour = 0, endHour = 6))
        assertTrue(StackedQuotaCalculator.isWithinHourWindow(currentHour = 23, startHour = 23, endHour = 6))
        assertTrue(StackedQuotaCalculator.isWithinHourWindow(currentHour = 4, startHour = 23, endHour = 6))
        assertFalse(StackedQuotaCalculator.isWithinHourWindow(currentHour = 12, startHour = 23, endHour = 6))
    }
}
