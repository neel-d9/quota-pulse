package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QuotaDao {

    // --- User Plans ---
    @Query("SELECT * FROM user_plans WHERE isActive = 1 ORDER BY simSlot ASC, id DESC")
    fun observeActivePlans(): Flow<List<UserPlanEntity>>

    @Query("SELECT * FROM user_plans ORDER BY isActive DESC, startDateEpochMs DESC")
    fun observeAllPlans(): Flow<List<UserPlanEntity>>

    @Query("SELECT * FROM user_plans WHERE isActive = 1 ORDER BY simSlot ASC, id DESC")
    suspend fun getActivePlansOnce(): List<UserPlanEntity>

    @Query("SELECT * FROM user_plans WHERE id = :planId LIMIT 1")
    suspend fun getPlanById(planId: Long): UserPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: UserPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: UserPlanEntity)

    @Query("UPDATE user_plans SET isActive = 0 WHERE simSlot = :simSlot")
    suspend fun deactivatePlansForSim(simSlot: Int)

    @Query("DELETE FROM user_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    // --- Addon Buckets (Top-ups, Bonuses, Carryovers) ---
    @Query("SELECT * FROM addon_buckets WHERE planId = :planId ORDER BY expiresAtEpochMs ASC")
    fun observeBucketsForPlan(planId: Long): Flow<List<AddonBucketEntity>>

    @Query("SELECT * FROM addon_buckets ORDER BY expiresAtEpochMs ASC")
    fun observeAllBuckets(): Flow<List<AddonBucketEntity>>

    @Query("SELECT * FROM addon_buckets WHERE planId = :planId ORDER BY expiresAtEpochMs ASC")
    suspend fun getBucketsForPlanOnce(planId: Long): List<AddonBucketEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBucket(bucket: AddonBucketEntity): Long

    @Update
    suspend fun updateBucket(bucket: AddonBucketEntity)

    @Delete
    suspend fun deleteBucket(bucket: AddonBucketEntity)

    @Query("DELETE FROM addon_buckets WHERE id = :bucketId")
    suspend fun deleteBucketById(bucketId: Long)

    // --- Usage Ledger ---
    @Query("SELECT * FROM usage_ledger WHERE planId = :planId ORDER BY dateKey DESC LIMIT 35")
    fun observeLedgerForPlan(planId: Long): Flow<List<UsageLedgerEntity>>

    @Query("SELECT * FROM usage_ledger ORDER BY dateKey DESC")
    fun observeAllLedgers(): Flow<List<UsageLedgerEntity>>

    @Query("SELECT * FROM usage_ledger WHERE planId = :planId AND dateKey = :dateKey LIMIT 1")
    suspend fun getLedgerEntry(planId: Long, dateKey: String): UsageLedgerEntity?

    @Query("SELECT * FROM usage_ledger WHERE planId = :planId ORDER BY dateKey DESC LIMIT 35")
    suspend fun getLedgerForPlanOnce(planId: Long): List<UsageLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLedger(entry: UsageLedgerEntity)

    // --- ISP Presets ---
    @Query("SELECT * FROM isp_presets ORDER BY isCustomUserPreset DESC, carrier ASC, priceInr ASC")
    fun observeAllPresets(): Flow<List<IspPresetEntity>>

    @Query("SELECT COUNT(*) FROM isp_presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: IspPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<IspPresetEntity>)

    @Update
    suspend fun updatePreset(preset: IspPresetEntity)

    @Query("DELETE FROM isp_presets WHERE id = :presetId")
    suspend fun deletePresetById(presetId: Long)

    // --- Alert Config ---
    @Query("SELECT * FROM alert_config WHERE id = 1 LIMIT 1")
    fun observeAlertConfig(): Flow<AlertConfigEntity?>

    @Query("SELECT * FROM alert_config WHERE id = 1 LIMIT 1")
    suspend fun getAlertConfigOnce(): AlertConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlertConfig(config: AlertConfigEntity)
}
