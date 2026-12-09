package com.example.data.local

import com.example.data.model.Carrier
import com.example.data.model.PresetCategory
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode

object IndianIspCatalogSeed {
    private const val GB = 1024.0

    fun getInitialPresets(): List<IspPresetEntity> = listOf(
        // ==================== RELIANCE JIO ====================
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Jio True 5G Hero",
            priceInr = 349,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            supports5gUnlimited = true,
            perksSummary = "2 GB/day · 28d · True 5G Unlimited + Unlimited Calls"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Jio Popular Daily",
            priceInr = 299,
            quotaMb = 1.5 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            supports5gUnlimited = false,
            perksSummary = "1.5 GB/day · 28d · Unlimited Calls · 100 SMS/day"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Jio Everyday Saver",
            priceInr = 249,
            quotaMb = 1.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            perksSummary = "1 GB/day · 28d · Unlimited Calls · 100 SMS/day"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Jio Heavy Streamer",
            priceInr = 399,
            quotaMb = 2.5 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            supports5gUnlimited = true,
            perksSummary = "2.5 GB/day · 28d · True 5G Unlimited"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "Jio 90-Day Bonus Pack",
            priceInr = 899,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 90,
            supports5gUnlimited = true,
            bonusMb = 20.0 * GB,
            perksSummary = "2 GB/day + 20 GB Bonus · 90d · True 5G Unlimited"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "Jio Annual True 5G",
            priceInr = 3599,
            quotaMb = 2.5 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 365,
            supports5gUnlimited = true,
            perksSummary = "2.5 GB/day · 365d · True 5G Unlimited"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.BULK_ENTRY.name,
            name = "Jio Value Entry",
            priceInr = 189,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 28,
            perksSummary = "2 GB Total · 28d · Unlimited Calls · Value Pack"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.POSTPAID.name,
            name = "Jio Postpaid 449",
            priceInr = 449,
            quotaMb = 75.0 * GB,
            cadenceType = QuotaCadence.BILLING_CYCLE.name,
            validityDays = 30,
            rolloverMode = RolloverMode.MONTHLY_CAP.name,
            rolloverCapMb = 200.0 * GB,
            supports5gUnlimited = true,
            perksSummary = "75 GB/cycle · Rollover up to 200 GB · True 5G"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Jio 1 GB Data Voucher",
            priceInr = 19,
            quotaMb = 1.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 1,
            perksSummary = "1 GB High-Speed Booster · 1 Day Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Jio 2 GB Data Voucher",
            priceInr = 29,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 2,
            perksSummary = "2 GB High-Speed Booster · 2 Days Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Jio 5G Upgrade Booster",
            priceInr = 51,
            quotaMb = 3.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 28,
            supports5gUnlimited = true,
            perksSummary = "3 GB 4G + Unlimited 5G Upgrade · Base Plan Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.JIO.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Jio 6 GB Data Pack",
            priceInr = 69,
            quotaMb = 6.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 7,
            perksSummary = "6 GB High-Speed Booster · 7 Days Validity"
        ),

        // ==================== BHARTI AIRTEL ====================
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Airtel 5G Daily Hero",
            priceInr = 379,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 30,
            supports5gUnlimited = true,
            perksSummary = "2 GB/day · 1 Month · Unlimited 5G + Spam Protection"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Airtel Daily 1.5 GB",
            priceInr = 349,
            quotaMb = 1.5 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            supports5gUnlimited = false,
            perksSummary = "1.5 GB/day · 28d · Unlimited Calls · 100 SMS/day"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Airtel Daily 1 GB",
            priceInr = 299,
            quotaMb = 1.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            perksSummary = "1 GB/day · 28d · Unlimited Calls · 100 SMS/day"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "Airtel 84-Day Unlimited 5G",
            priceInr = 979,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 84,
            supports5gUnlimited = true,
            perksSummary = "2 GB/day · 84d · Unlimited 5G + Xstream Play"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "Airtel Annual 5G Pack",
            priceInr = 3599,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 365,
            supports5gUnlimited = true,
            perksSummary = "2 GB/day · 365d · Unlimited 5G Data"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.BULK_ENTRY.name,
            name = "Airtel Smart Value",
            priceInr = 199,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 28,
            perksSummary = "2 GB Total · 28d · Unlimited Calls · 100 SMS/day"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.POSTPAID.name,
            name = "Airtel Infinity 449",
            priceInr = 449,
            quotaMb = 40.0 * GB,
            cadenceType = QuotaCadence.BILLING_CYCLE.name,
            validityDays = 30,
            rolloverMode = RolloverMode.MONTHLY_CAP.name,
            rolloverCapMb = 200.0 * GB,
            supports5gUnlimited = true,
            perksSummary = "40 GB/cycle · Rollover up to 200 GB · Unlimited 5G"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Airtel 1 GB Booster",
            priceInr = 22,
            quotaMb = 1.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 1,
            perksSummary = "1 GB Instant Top-Up · 1 Day Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Airtel 2 GB Booster",
            priceInr = 33,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 1,
            perksSummary = "2 GB Instant Top-Up · 1 Day Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Airtel 5 GB Weekly Add-on",
            priceInr = 77,
            quotaMb = 5.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 7,
            perksSummary = "5 GB High-Speed Booster · 7 Days Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.AIRTEL.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Airtel 20 GB Unlimited 2-Day",
            priceInr = 99,
            quotaMb = 20.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 2,
            perksSummary = "20 GB FUP High-Speed Sprint · 2 Days Validity"
        ),

        // ==================== VODAFONE IDEA (Vi) ====================
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Vi Hero Unlimited 365",
            priceInr = 365,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            rolloverMode = RolloverMode.WEEKEND_SAT_SUN.name,
            freeWindowStartHour = 0,
            freeWindowEndHour = 6,
            bonusMb = 2.0 * GB,
            perksSummary = "2 GB/day · Weekend Rollover · Binge All Night 12–6 AM · 2 GB Data Delight"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "Vi SuperHero 409",
            priceInr = 409,
            quotaMb = 2.5 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 28,
            rolloverMode = RolloverMode.WEEKEND_SAT_SUN.name,
            freeWindowStartHour = 0,
            freeWindowEndHour = 12,
            bonusMb = 2.0 * GB,
            perksSummary = "2.5 GB/day · Half-Day Free 12 AM–12 PM · Weekend Rollover"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "Vi Hero 84-Day Rollover",
            priceInr = 979,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 84,
            rolloverMode = RolloverMode.WEEKEND_SAT_SUN.name,
            freeWindowStartHour = 0,
            freeWindowEndHour = 6,
            bonusMb = 2.0 * GB,
            perksSummary = "2 GB/day · 84d · Weekend Rollover · Binge All Night 12–6 AM"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "Vi Annual Hero 3799",
            priceInr = 3799,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 365,
            rolloverMode = RolloverMode.WEEKEND_SAT_SUN.name,
            freeWindowStartHour = 0,
            freeWindowEndHour = 6,
            perksSummary = "2 GB/day · 365d · Weekend Rollover + Night Binge"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.BULK_ENTRY.name,
            name = "Vi Basic 199",
            priceInr = 199,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 28,
            perksSummary = "2 GB Total · 28d · Unlimited Calls"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.POSTPAID.name,
            name = "Vi Max Postpaid 451",
            priceInr = 451,
            quotaMb = 50.0 * GB,
            cadenceType = QuotaCadence.BILLING_CYCLE.name,
            validityDays = 30,
            rolloverMode = RolloverMode.MONTHLY_CAP.name,
            rolloverCapMb = 200.0 * GB,
            freeWindowStartHour = 0,
            freeWindowEndHour = 6,
            perksSummary = "50 GB/cycle · Rollover 200 GB · Night Free 12–6 AM"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Vi 1 GB Mini Booster",
            priceInr = 23,
            quotaMb = 1.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 1,
            perksSummary = "1 GB Instant Data Top-Up · 1 Day Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Vi 2 GB Booster",
            priceInr = 33,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 2,
            perksSummary = "2 GB Instant Data Top-Up · 2 Days Validity"
        ),
        IspPresetEntity(
            carrier = Carrier.VI.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "Vi 8 GB Monthly Add-on",
            priceInr = 169,
            quotaMb = 8.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 30,
            perksSummary = "8 GB Bulk Data Booster · 30 Days Validity"
        ),

        // ==================== BSNL MOBILE ====================
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.DAILY_PACK.name,
            name = "BSNL Value 199",
            priceInr = 199,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 30,
            perksSummary = "2 GB/day · 30d · Unlimited Voice · 100 SMS/day"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "BSNL Extended 485",
            priceInr = 485,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 80,
            perksSummary = "2 GB/day · 80d · Budget Long-Validity Pack"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "BSNL Work-From-Home 599",
            priceInr = 599,
            quotaMb = 3.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 84,
            perksSummary = "3 GB/day · 84d · High Daily Cap + Unlimited Calls"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "BSNL Annual 600 GB Bulk",
            priceInr = 1999,
            quotaMb = 600.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 365,
            perksSummary = "600 GB No-Daily-Limit Bulk · 365d · Unlimited Calls"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.QUARTERLY_ANNUAL.name,
            name = "BSNL Super Annual 2399",
            priceInr = 2399,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.DAILY_RESET.name,
            validityDays = 395,
            perksSummary = "2 GB/day · 395d · Maximum Value Annual Pack"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.BULK_ENTRY.name,
            name = "BSNL Secondary SIM 107",
            priceInr = 107,
            quotaMb = 3.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 35,
            perksSummary = "3 GB Total · 35d · 200 Min Voice · Secondary SIM Favorite"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "BSNL 2 GB Mini Voucher",
            priceInr = 16,
            quotaMb = 2.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 1,
            perksSummary = "2 GB Ultra-Low-Cost Booster · 1 Day"
        ),
        IspPresetEntity(
            carrier = Carrier.BSNL.name,
            category = PresetCategory.DATA_BOOSTER.name,
            name = "BSNL 40 GB Work Booster",
            priceInr = 151,
            quotaMb = 40.0 * GB,
            cadenceType = QuotaCadence.BULK_LUMPSUM.name,
            validityDays = 28,
            perksSummary = "40 GB High-Speed Lumpsum Booster · 28 Days"
        )
    )
}
