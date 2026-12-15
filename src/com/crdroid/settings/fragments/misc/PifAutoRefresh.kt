/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.misc

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.core.SubSettingLauncher
import com.crdroid.settings.fragments.misc.PifFetcher.PifChannel
import com.crdroid.settings.fragments.misc.PifFetcher.PifDevice
import com.crdroid.settings.fragments.misc.PifFetcher.PifFetchResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val VENDING_PACKAGE = "com.android.vending"

/**
 * Periodic auto-refresh (every 6, 12 or 24 hours, 24 by default) of a fingerprint that was
 * fetched online. Adapted from crDroid 16: the config lives in the attestation config
 * service (pif_config) instead of Settings.Secure, and a device with no config at all is
 * seeded from the suggested Pixel profile on the first run once a network is available.
 */
object PifAutoRefresh {
    private const val TAG = "PifAutoRefresh"

    const val ENABLED_KEY = "spoof_pif_auto_refresh"
    /** JSON {channel, device, model} of the last online fetch; absent otherwise. */
    const val SOURCE_KEY = "spoof_pif_auto_source"

    /** Hours between refresh checks. Unset means [DEFAULT_REFRESH_INTERVAL_HOURS]. */
    const val REFRESH_INTERVAL_KEY = "spoof_pif_auto_refresh_interval_hours"

    /** Refresh intervals offered on the Play Integrity Fix screen, in display order. */
    val REFRESH_INTERVAL_OPTIONS = listOf(6, 12, 24)
    private const val DEFAULT_REFRESH_INTERVAL_HOURS = 24

    // Must not clash with other JobScheduler ids used by the Settings app.
    private const val JOB_ID = 0x7b0c03

    private const val CHANNEL_ID = "pif_auto_refresh"
    private const val NOTIFY_ID = 0x7b0e

    private const val PREFS = "pif_auto_refresh"
    private const val PREF_LAST_CHECKED = "last_checked"
    private const val PREF_LAST_UPDATED = "last_updated"

    private const val PIF_CONFIG = "pif_config"
    private const val SETTINGS_DESTINATION =
        "com.crdroid.settings.fragments.misc.PlayIntegritySettings"

    private val FINGERPRINT_REGEX =
        Regex("""[^/:\s]+/[^/:\s]+/[^/:\s]+:[^/:\s]+/[^/:\s]+/[^/:\s]+:[^/:\s]+/[^/:\s]+""")

    private val FLAG_KEYS = listOf(
        "spoofBuild", "spoofProps", "spoofProvider", "spoofSignature",
        "spoofVendingBuild", "spoofVendingSdk", "DEBUG", "verboseLogs",
    )

    private val DEFAULT_SPOOF_FLAGS = linkedMapOf(
        "spoofBuild" to "true",
        "spoofProps" to "true",
        "spoofProvider" to "false",
        "spoofSignature" to "false",
        "spoofVendingBuild" to "true",
        "spoofVendingSdk" to "false",
        "DEBUG" to "false",
    )

    data class Source(val channel: PifChannel, val device: String, val model: String)

    fun isEnabled(context: Context): Boolean =
        Settings.Secure.getInt(context.contentResolver, ENABLED_KEY, 1) == 1

    fun setEnabled(context: Context, enabled: Boolean) {
        Settings.Secure.putInt(context.contentResolver, ENABLED_KEY, if (enabled) 1 else 0)
        sync(context)
    }

    fun refreshIntervalHours(context: Context): Int =
        Settings.Secure.getInt(
            context.contentResolver, REFRESH_INTERVAL_KEY, DEFAULT_REFRESH_INTERVAL_HOURS,
        ).takeIf { it in REFRESH_INTERVAL_OPTIONS } ?: DEFAULT_REFRESH_INTERVAL_HOURS

    fun setRefreshIntervalHours(context: Context, hours: Int) {
        if (hours !in REFRESH_INTERVAL_OPTIONS) return
        Settings.Secure.putInt(context.contentResolver, REFRESH_INTERVAL_KEY, hours)
        sync(context)
    }

    fun readSource(context: Context): Source? = runCatching {
        val raw = Settings.Secure.getString(context.contentResolver, SOURCE_KEY)
        if (raw.isNullOrBlank()) return null
        val json = JSONObject(raw)
        Source(
            channel = PifChannel.fromName(json.getString("channel")),
            device = json.getString("device").ifEmpty { return null },
            model = json.optString("model"),
        )
    }.getOrNull()

    fun setSource(context: Context, channel: PifChannel, device: PifDevice) {
        val json = JSONObject()
            .put("channel", channel.name)
            .put("device", device.device)
            .put("model", device.model)
        Settings.Secure.putString(context.contentResolver, SOURCE_KEY, json.toString())
        sync(context)
    }

    fun clearSource(context: Context) {
        Settings.Secure.putString(context.contentResolver, SOURCE_KEY, null)
        sync(context)
    }

    fun lastChecked(context: Context): Long? =
        if (!isUnlocked(context)) null
        else prefs(context).getLong(PREF_LAST_CHECKED, 0L).takeIf { it > 0 }

    fun sync(context: Context) {
        val ctx = context.applicationContext
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        val hasSource = readSource(ctx) != null
        val hasConfig = runCatching { readConfig(ctx).isNotBlank() }.getOrDefault(false)
        if (!isEnabled(ctx) || (!hasSource && hasConfig)) {
            js.cancel(JOB_ID)
            return
        }
        val interval = TimeUnit.HOURS.toMillis(refreshIntervalHours(ctx).toLong())
        if (js.getPendingJob(JOB_ID)?.intervalMillis == interval) return
        js.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(ctx, PifRefreshJobService::class.java))
                .setPeriodic(interval)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build()
        )
    }

    @Synchronized
    fun runRefresh(context: Context): Boolean {
        val ctx = context.applicationContext
        if (!isUnlocked(ctx)) return false
        if (!isEnabled(ctx)) return true
        val source = readSource(ctx) ?: return seedIfEmpty(ctx)

        val beforeRaw = runCatching { readConfig(ctx) }.getOrNull().orEmpty()
            .takeIf { it.isNotBlank() }
        val before = beforeRaw
            ?.let { runCatching { JSONObject(it.trim()) }.getOrNull() }
        if (before == null || before.optString("DEVICE") != source.device) {
            // Deleted or replaced outside the screen: this is no longer the fetched config.
            Log.i(TAG, "Config no longer matches ${source.device}; stopping auto-refresh")
            clearSource(ctx)
            return true
        }

        prefs(ctx).edit().putLong(PREF_LAST_CHECKED, System.currentTimeMillis()).apply()

        val result = runCatching {
            val list = PifFetcher.fetchDevices(source.channel)
            val device = list.devices.firstOrNull { it.device == source.device }
                ?: return@runCatching null
            PifFetcher.buildConfig(device, source.channel, list.apiKey)
        }.onFailure { Log.w(TAG, "Fetch failed", it) }.getOrNull()
        if (result !is PifFetchResult.Success) {
            Log.i(TAG, "No fingerprint for ${source.device} on ${source.channel}: $result")
            return true
        }

        val newFp = result.pifData.optString("FINGERPRINT")
        val oldFp = before.optString("FINGERPRINT")
        if (!isValidFingerprint(newFp) || newFp == oldFp) return true
        // Same channel should only move forward; never trade for an older patch.
        val newPatch = result.pifData.optString("SECURITY_PATCH")
        val oldPatch = before.optString("SECURITY_PATCH")
        if (newPatch.isNotEmpty() && oldPatch.isNotEmpty() && newPatch < oldPatch) {
            Log.i(TAG, "Skipping $newFp: patch $newPatch is older than $oldPatch")
            return true
        }

        // The user may have changed things while we were on the network.
        if (runCatching { readConfig(ctx) }.getOrNull().orEmpty() != beforeRaw ||
            readSource(ctx) != source || !isEnabled(ctx)) {
            return true
        }

        val merged = mergeFetchedConfig(result.pifData, beforeRaw)
        if (!writeConfig(ctx, merged)) {
            Log.w(TAG, "Failed to write the refreshed config")
            return true
        }
        // Clear Play Store data only once the new fingerprint is really in place.
        val applied = runCatching {
            JSONObject(readConfig(ctx)).optString("FINGERPRINT") == newFp
        }.getOrDefault(false)
        if (!applied) {
            Log.w(TAG, "Refreshed config did not stick; leaving Play Store data alone")
            return true
        }

        Log.i(TAG, "Applied $newFp")
        try {
            ctx.packageManager.clearApplicationUserData(VENDING_PACKAGE, null)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear Play Store data", e)
        }
        prefs(ctx).edit().putLong(PREF_LAST_UPDATED, System.currentTimeMillis()).apply()
        postUpdated(ctx, result.model, newPatch)
        return true
    }

    /**
     * First run on a device that never had a PIF config: fetch the Pixel profile whose
     * launch SDK best matches this device and store it, so the feature works straight
     * after boot without a manual import. A config the user imported or edited is never
     * touched, and deleting a fetched config stops auto-refresh instead of re-seeding.
     */
    private fun seedIfEmpty(ctx: Context): Boolean {
        val current = runCatching { readConfig(ctx) }.getOrNull().orEmpty()
        if (current.isNotBlank()) return true
        val list = runCatching { PifFetcher.fetchDevices(PifChannel.LATEST_RELEASE) }
            .onFailure { Log.w(TAG, "Seed fetch failed", it) }.getOrNull() ?: return true
        val suggested = PifFetcher.suggestedDevices(list.devices, PifFetcher.currentInitialSdk())
        val device = list.devices.firstOrNull { it.device in suggested } ?: return true
        val result = runCatching {
            PifFetcher.buildConfig(device, PifChannel.LATEST_RELEASE, list.apiKey)
        }.getOrNull()
        if (result !is PifFetchResult.Success) {
            Log.i(TAG, "No seed fingerprint for ${device.device}: $result")
            return true
        }
        val fingerprint = result.pifData.optString("FINGERPRINT")
        if (!isValidFingerprint(fingerprint)) return true
        if (!writeConfig(ctx, mergeFetchedConfig(result.pifData, null))) {
            Log.w(TAG, "Failed to write the seeded config")
            return true
        }
        runCatching { ActivityManager.getService().setAttestationConfig("pif_enabled", "1") }
        setSource(ctx, PifChannel.LATEST_RELEASE, device)
        Log.i(TAG, "Seeded $fingerprint for ${device.device}")
        postUpdated(ctx, result.model, result.pifData.optString("SECURITY_PATCH"))
        return true
    }

    /**
     * Manual on-demand fetch from Google's Pixel Beta / Canary endpoints (same sources as
     * crDroid 16 / Evolution-X). Preserves existing advanced spoof flags, saves the profile,
     * and enables PIF so clean-flash users can turn it on with a single tap.
     */
    @Synchronized
    fun fetchNow(context: Context): String {
        val channels = listOf(PifChannel.LATEST_RELEASE, PifChannel.CANARY, PifChannel.COMMUNITY_GITHUB)
        var lastError = "No Pixel fingerprint available"
        for (channel in channels) {
            try {
                return fetchDevice(context, channel, null)
            } catch (e: Exception) {
                lastError = e.message ?: "Fetch failed"
            }
        }
        throw IllegalStateException(lastError)
    }

    /**
     * Manual on-demand fetch for a specific [channel] and optional Pixel [deviceCode]
     * (null = auto-pick recommended Pixel for this device's launch SDK).
     */
    @Synchronized
    fun fetchDevice(context: Context, channel: PifChannel, deviceCode: String?): String {
        val ctx = context.applicationContext
        val list = PifFetcher.fetchDevices(channel)
        if (list.devices.isEmpty()) {
            throw IllegalStateException("No Pixel devices available on $channel")
        }
        val device = if (deviceCode.isNullOrBlank()) {
            val suggested = PifFetcher.suggestedDevices(list.devices, PifFetcher.currentInitialSdk())
            list.devices.firstOrNull { it.device in suggested } ?: list.devices.first()
        } else {
            val modelName = PifFetcher.DEVICE_MODEL_MAP[deviceCode] ?: deviceCode
            list.devices.firstOrNull { it.device.equals(deviceCode, ignoreCase = true) }
                ?: throw IllegalStateException("$modelName ($deviceCode) is not available on $channel")
        }
        val result = PifFetcher.buildConfig(device, channel, list.apiKey)
        if (result !is PifFetchResult.Success) {
            val err = (result as? PifFetchResult.Error)?.message ?: "Failed to fetch profile"
            throw IllegalStateException(err)
        }
        val fingerprint = result.pifData.optString("FINGERPRINT")
        if (!isValidFingerprint(fingerprint)) {
            throw IllegalStateException("Invalid fingerprint returned")
        }
        val existingRaw = runCatching { readConfig(ctx) }.getOrNull().takeIf { !it.isNullOrBlank() }
        val merged = mergeFetchedConfig(result.pifData, existingRaw)
        ActivityManager.getService().setAttestationConfig(PIF_CONFIG, merged)
        ActivityManager.getService().setAttestationConfig("pif_enabled", "1")
        setSource(ctx, channel, device)
        if (isUnlocked(ctx)) {
            val now = System.currentTimeMillis()
            prefs(ctx).edit()
                .putLong(PREF_LAST_CHECKED, now)
                .putLong(PREF_LAST_UPDATED, now)
                .apply()
        }
        Log.i(TAG, "Manually fetched $fingerprint (${result.model}) from $channel")
        return result.model
    }

    private fun readConfig(ctx: Context): String =
        ActivityManager.getService().getAttestationConfig().getString(PIF_CONFIG, "").orEmpty()

    private fun writeConfig(ctx: Context, value: String): Boolean = runCatching {
        ActivityManager.getService().setAttestationConfig(PIF_CONFIG, value)
        true
    }.getOrDefault(false)

    private fun isValidFingerprint(value: String) = FINGERPRINT_REGEX.matches(value.trim())

    private fun mergeFetchedConfig(pifData: JSONObject, existingRaw: String?): String {
        val existing = existingRaw?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (existing != null) {
            for (key in FLAG_KEYS) {
                if (existing.has(key)) pifData.put(key, existing.get(key))
            }
        }
        for ((key, value) in DEFAULT_SPOOF_FLAGS) {
            if (!pifData.has(key)) pifData.put(key, value)
        }
        return pifData.toString(2)
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun isUnlocked(ctx: Context): Boolean =
        ctx.getSystemService(UserManager::class.java)?.isUserUnlocked != false

    private fun postUpdated(ctx: Context, model: String, patch: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                ctx.getString(R.string.oa_pif_auto_refresh_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = ctx.getString(R.string.oa_pif_auto_refresh_channel_description)
            }
        )
        val open = SubSettingLauncher(ctx)
            .setDestination(SETTINGS_DESTINATION)
            .setTitleRes(R.string.oa_pif_title)
            .setSourceMetricsCategory(MetricsProto.MetricsEvent.CRDROID_SETTINGS)
            .toIntent()
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val contentIntent = PendingIntent.getActivity(
            ctx, NOTIFY_ID, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = ctx.getString(
            R.string.oa_pif_auto_refresh_notification_text, model, patch.ifEmpty { "-" },
        )
        nm.notify(
            NOTIFY_ID,
            Notification.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
                .setContentTitle(ctx.getString(R.string.oa_pif_auto_refresh_notification_title))
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build(),
        )
    }
}

class PifRefreshJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            runCatching { PifAutoRefresh.runRefresh(applicationContext) }
            // Periodic: a miss is simply retried at the next slot.
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}

/** Schedules the persisted refresh job at boot; the job itself waits for a network. */
class PifBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PifAutoRefresh.sync(context)
    }
}