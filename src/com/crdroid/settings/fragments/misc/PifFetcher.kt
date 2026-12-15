/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.misc

import android.os.Build
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.math.abs

/**
 * Pixel fingerprint sources for Play Integrity Fix, moved out of the fragment unchanged:
 *
 *  - [PifChannel.LATEST_RELEASE]: developer.android.com beta OTA list, fingerprint and patch
 *    level read from the OTA metadata.
 *  - [PifChannel.CANARY]: the beta download pages for the device table, then the Android Flash
 *    Tool API for the newest canary build, patch level from the Pixel bulletin.
 *
 * Every call does network I/O and must run off the main thread.
 */
object PifFetcher {
    private const val TAG = "PifFetcher"

    private const val GOOGLE_URL = "https://developer.android.com"
    private const val FLASH_URL = "https://flash.android.com"
    private const val FLASH_API = "https://content-flashstation-pa.googleapis.com/v1/builds"
    private const val PIXEL_BULLETIN_URL = "https://source.android.com/docs/security/bulletin/pixel"
    private const val GITHUB_API_HOST = "api.github.com"
    private const val GITHUB_RAW_HOST = "raw.githubusercontent.com"
    private const val COMMUNITY_REPO = "Vagelis1608/get_the_canary_miner"
    private const val COMMUNITY_BETAS_URL = "https://$GITHUB_API_HOST/repos/$COMMUNITY_REPO/contents/betas"
    private const val COMMUNITY_RAW_BETAS_BASE = "https://$GITHUB_RAW_HOST/$COMMUNITY_REPO/main/betas"
    private val FALLBACK_COMMUNITY_TRACKS = listOf("daifuku", "cinnamonbun")
    private val RELEASED_DATE_REGEX = Regex("""(?im)^#\s*Released:\s*(\d{4}-\d{2}-\d{2})""")
    private val PATCH_DATE_REGEX = Regex("""(?im)^(?:SECURITY_PATCH|ro\.build\.version\.security_patch)\s*=\s*(\d{4}-\d{2}-\d{2})""")
    private val INCREMENTAL_REGEX = Regex("""(?im)^INCREMENTAL\s*=\s*(\d+)""")

    private val VERSIONS_REGEX =
        Regex("""(?:https://developer\.android\.com)?/about/versions/(\d+)""")

    enum class PifChannel {
        LATEST_RELEASE,
        CANARY,
        COMMUNITY_GITHUB;

        companion object {
            fun fromName(name: String): PifChannel = when (name) {
                "DAIFUKU_BETA" -> COMMUNITY_GITHUB
                else -> valueOf(name)
            }
        }
    }

    data class PifDevice(
        val product: String,
        val device: String,
        val model: String,
        val otaUrl: String,
    )

    sealed class PifFetchResult {
        data class Success(val model: String, val pifData: JSONObject) : PifFetchResult()
        data class Error(val message: String) : PifFetchResult()
    }

    /** Devices offered by [channel] and, for Canary, the Flash Tool API key. */
    data class DeviceList(val devices: List<PifDevice>, val apiKey: String?)

    val DEVICE_MODEL_MAP = mapOf(
        "oriole" to "Pixel 6",
        "raven" to "Pixel 6 Pro",
        "bluejay" to "Pixel 6a",
        "panther" to "Pixel 7",
        "cheetah" to "Pixel 7 Pro",
        "lynx" to "Pixel 7a",
        "shiba" to "Pixel 8",
        "tangorpro" to "Pixel Tablet",
        "felix" to "Pixel Fold",
        "husky" to "Pixel 8 Pro",
        "akita" to "Pixel 8a",
        "tokay" to "Pixel 9",
        "caiman" to "Pixel 9 Pro",
        "komodo" to "Pixel 9 Pro XL",
        "comet" to "Pixel 9 Pro Fold",
        "tegu" to "Pixel 9a",
        "frankel" to "Pixel 10",
        "blazer" to "Pixel 10 Pro",
        "mustang" to "Pixel 10 Pro XL",
        "rango" to "Pixel 10 Pro Fold",
        "stallion" to "Pixel 10a",
        "yogi" to "Pixel 11 Pro Fold",
        "kodiak" to "Pixel 11 Pro XL",
        "grizzly" to "Pixel 11 Pro",
        "cubs" to "Pixel 11",
        "formosan" to "Pixel 11a",
    )

    /** SDK level each Pixel launched with. */
    private val DEVICE_INITIAL_SDK = mapOf(
        "oriole" to 31, "raven" to 31,
        "bluejay" to 32,
        "panther" to 33, "cheetah" to 33, "lynx" to 33, "felix" to 33, "tangorpro" to 33,
        "shiba" to 34, "husky" to 34, "akita" to 34,
        "tokay" to 34, "caiman" to 34, "komodo" to 34, "comet" to 34,
        "tegu" to 35,
        "stallion" to 36, "frankel" to 36, "blazer" to 36, "mustang" to 36, "rango" to 36,
        "cubs" to 37, "grizzly" to 37, "kodiak" to 37, "yogi" to 37, "formosan" to 37,
    )

    /** Lowest launch SDK of any Pixel above; older devices are matched to it. */
    private const val MIN_PIXEL_INITIAL_SDK = 31

    /** SDK level each device launched with. Unknown devices fall back to 32. */
    fun initialSdkIntFor(device: String): String =
        (DEVICE_INITIAL_SDK[device] ?: 32).toString()

    /** The SDK level this device first shipped with. */
    fun currentInitialSdk(): Int =
        Build.VERSION.DEVICE_INITIAL_SDK_INT.takeIf { it > 0 } ?: Build.VERSION.SDK_INT

    /**
     * Codenames in [devices] whose launch SDK best matches [deviceInitialSdk]: the
     * closest level offered, the lower one on a tie. Devices at or below 31 are
     * matched as 31, so oriole/raven are preferred, then bluejay. Codenames with no
     * known launch SDK are never suggested.
     */
    fun suggestedDevices(devices: List<PifDevice>, deviceInitialSdk: Int): Set<String> {
        val levels = devices.mapNotNull { DEVICE_INITIAL_SDK[it.device] }.distinct()
        if (levels.isEmpty()) return emptySet()
        val target = deviceInitialSdk.coerceAtLeast(MIN_PIXEL_INITIAL_SDK)
        val best = levels.minWith(compareBy<Int>({ abs(it - target) }, { it }))
        return devices.filter { DEVICE_INITIAL_SDK[it.device] == best }
            .mapTo(mutableSetOf()) { it.device }
    }

    fun fetchDevices(channel: PifChannel): DeviceList = when (channel) {
        PifChannel.LATEST_RELEASE -> DeviceList(fetchAvailableDevices(), null)
        PifChannel.CANARY -> fetchAvailableCanaryDevices().let { DeviceList(it.first, it.second) }
        PifChannel.COMMUNITY_GITHUB -> DeviceList(fetchAvailableCommunityDevices(), null)
    }

    fun buildConfig(device: PifDevice, channel: PifChannel, apiKey: String?): PifFetchResult =
        when (channel) {
            PifChannel.LATEST_RELEASE -> buildPifFromDevice(device)
            PifChannel.CANARY -> buildCanaryPifFromDevice(device, apiKey ?: "")
            PifChannel.COMMUNITY_GITHUB -> buildCommunityPifFromDevice(device)
        }

    // ---- Latest release (beta OTA) ---------------------------------------------------------

    private fun fetchPartialUrl(url: String, maxBytes: Int): String {
        val conn = URL(url).openConnection()
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.getInputStream().use { input ->
            val buf = ByteArray(512)
            val sb = StringBuilder()
            var total = 0
            while (total < maxBytes) {
                val read = input.read(buf)
                if (read == -1) break
                sb.append(String(buf, 0, read, StandardCharsets.ISO_8859_1))
                total += read
            }
            return sb.toString()
        }
    }

    private fun fetchKnownVersions(): List<Int> {
        val versionsHtml = URL("$GOOGLE_URL/about/versions").readText(StandardCharsets.UTF_8)
        return VERSIONS_REGEX.findAll(versionsHtml)
            .map { it.groupValues[1].toInt() }.toSet().sortedDescending()
    }

    /** Scrapes the developer site for every device with a beta OTA. */
    private fun fetchAvailableDevices(): List<PifDevice> {
        val knownVersions = fetchKnownVersions()

        val maxVersion = knownVersions.firstOrNull() ?: return emptyList()
        val versions = listOf(maxVersion + 1) + knownVersions

        for (version in versions) {
            try {
                val downloadUrl = "$GOOGLE_URL/about/versions/$version/download-ota"
                val otaHtml = URL(downloadUrl).readText(StandardCharsets.UTF_8)
                val otaList = Regex("""href="(https://dl\.google\.com/[^"]*ota/([^/"]+_beta)[^"]*?)"""")
                    .findAll(otaHtml).map { it.groupValues[1] to it.groupValues[2] }.toList()
                if (otaList.isEmpty()) continue

                val devices = mutableListOf<PifDevice>()
                val seen = mutableSetOf<String>()
                for ((otaUrl, product) in otaList) {
                    val device = product.replace("_beta", "")
                    if (device in seen) continue
                    seen.add(device)
                    val model = DEVICE_MODEL_MAP[device] ?: device
                    devices.add(PifDevice(product, device, model, otaUrl))
                }
                if (devices.isNotEmpty()) return devices
            } catch (_: Exception) { continue }
        }
        return emptyList()
    }

    /** Reads the OTA metadata of [pifDevice] and builds the config from it. */
    private fun buildPifFromDevice(pifDevice: PifDevice): PifFetchResult {
        try {
            val partial = fetchPartialUrl(pifDevice.otaUrl, 4096)

            val fingerprint = Regex("""post-build=(.*)""").find(partial)?.groupValues?.get(1)?.trim()
                ?: return PifFetchResult.Error("Could not extract fingerprint")
            val securityPatch = Regex("""security-patch-level=(.*)""").find(partial)?.groupValues?.get(1)?.trim()
                ?: return PifFetchResult.Error("Could not extract security patch")

            val fpParts = fingerprint.split("/")
            val release = fpParts.getOrNull(2)?.substringAfter(":", "") ?: ""
            val buildId = fpParts.getOrNull(3) ?: ""

            val pifJson = JSONObject().apply {
                put("TYPE", "user")
                put("TAGS", "release-keys")
                put("ID", buildId)
                put("BRAND", "google")
                put("DEVICE", pifDevice.device)
                put("FINGERPRINT", fingerprint)
                put("MANUFACTURER", "Google")
                put("MODEL", pifDevice.model)
                put("PRODUCT", pifDevice.product)
                put("RELEASE", release)
                put("SECURITY_PATCH", securityPatch)
                put("DEVICE_INITIAL_SDK_INT", initialSdkIntFor(pifDevice.device))
            }
            return PifFetchResult.Success(pifDevice.model, pifJson)
        } catch (e: Exception) {
            return PifFetchResult.Error("Failed: ${e.message}")
        }
    }

    // ---- Canary (Flash Tool) ---------------------------------------------------------------

    private fun fetchAvailableCanaryDevices(): Pair<List<PifDevice>, String?> {
        try {
            val knownVersions = fetchKnownVersions()

            val maxVersion = knownVersions.firstOrNull() ?: return emptyList<PifDevice>() to null
            val versions = listOf(maxVersion + 1) + knownVersions

            for (version in versions) {
                try {
                    val latestHtml = URL("$GOOGLE_URL/about/versions/$version")
                        .readText(StandardCharsets.UTF_8)

                    // Beta download pages: factory images (".../download") and OTAs
                    // (".../download-ota"), either for the base release or a QPR.
                    val pages = Regex(
                        """href="(/about/versions/$version(?:/qpr(\d+))?/download(?:-ota)?)""""
                    ).findAll(latestHtml)
                        .map { it.groupValues[1] to (it.groupValues[2].toIntOrNull() ?: 0) }
                        .toList()
                    if (pages.isEmpty()) continue

                    // Newest QPR (or the base release when there is none), then the
                    // longer of its FI / OTA device tables, as autopif does.
                    val newestQpr = pages.maxOf { it.second }
                    val devices = pages.filter { it.second == newestQpr }
                        .map { it.first }
                        .distinct()
                        .mapNotNull { path ->
                            try {
                                parseDeviceTable(URL("$GOOGLE_URL$path").readText(StandardCharsets.UTF_8))
                            } catch (e: Exception) {
                                Log.d(TAG, "Failed to read $path: ${e.message}")
                                null
                            }
                        }
                        .maxByOrNull { it.size }
                        .orEmpty()

                    if (devices.isEmpty()) continue

                    val flashHtml = URL(FLASH_URL).readText(StandardCharsets.UTF_8)
                    return devices to extractFlashApiKey(flashHtml)
                } catch (_: Exception) { continue }
            }

            return emptyList<PifDevice>() to null
        } catch (e: Exception) {
            Log.e(TAG, "Canary device fetch failed", e)
            return emptyList<PifDevice>() to null
        }
    }

    private val DEVICE_ROW_REGEX = Regex(
        """<tr id="([^"]+)">\s*<td[^>]*>([^<]+)</td>""",
        RegexOption.DOT_MATCHES_ALL
    )

    private val API_KEY_REGEX = Regex("""AIza[0-9A-Za-z_-]{35}""")

    /** Parses a beta download page's device table into codename/model pairs. */
    private fun parseDeviceTable(html: String): List<PifDevice> {
        val devices = mutableListOf<PifDevice>()
        val seen = mutableSetOf<String>()
        DEVICE_ROW_REGEX.findAll(html).forEach { match ->
            val device = match.groupValues[1]
            if (!seen.add(device)) return@forEach
            val model = match.groupValues[2].trim()
                .ifEmpty { DEVICE_MODEL_MAP[device] ?: device }
            devices.add(PifDevice(product = "${device}_beta", device = device, model = model, otaUrl = ""))
        }
        return devices
    }

    /**
     * The Flash Tool key lives in the page's data-client-config attribute (HTML-escaped
     * JSON). Look there first so another Google key on the page is never picked up,
     * and only fall back to scanning the whole page.
     */
    private fun extractFlashApiKey(html: String): String? {
        val clientConfig = Regex("""data-client-config="([^"]*)"""").find(html)?.groupValues?.get(1)
        return clientConfig?.let { API_KEY_REGEX.find(it)?.value }
            ?: API_KEY_REGEX.find(html)?.value
    }

    private fun buildCanaryPifFromDevice(pifDevice: PifDevice, apiKey: String): PifFetchResult {
        try {
            if (apiKey.isEmpty()) return PifFetchResult.Error("Flash Tool API key unavailable")

            val buildsUrl = "$FLASH_API?product=${pifDevice.product}&key=$apiKey"
            val buildsConn = URL(buildsUrl).openConnection().apply {
                setRequestProperty("Referer", FLASH_URL)
                setRequestProperty("X-Goog-Api-Key", apiKey)
                connectTimeout = 15000
                readTimeout = 15000
            }
            val buildsJson = buildsConn.getInputStream().use {
                it.readBytes().toString(StandardCharsets.UTF_8)
            }

            val root = JSONObject(buildsJson)
            val buildsArray = root.optJSONArray("flashstationBuild")
                ?: return PifFetchResult.Error("No flashstationBuild array in Flash Tool response")

            var id: String? = null
            var incremental: String? = null
            var canaryId: String? = null

            for (i in buildsArray.length() - 1 downTo 0) {
                val b = buildsArray.optJSONObject(i) ?: continue
                val meta = b.optJSONObject("previewMetadata") ?: continue
                if (!meta.optBoolean("canary")) continue

                val rc = b.optString("releaseCandidateName")
                val bid = b.optString("buildId")
                if (rc.isEmpty() || bid.isEmpty()) continue

                id = rc
                incremental = bid
                canaryId = meta.optString("id").takeIf { it.contains("canary-") }
                break
            }

            if (id == null || incremental == null) {
                return PifFetchResult.Error("No canary build found for ${pifDevice.product}")
            }

            val fingerprint =
                "google/${pifDevice.product}/${pifDevice.device}:CANARY/$id/$incremental:user/release-keys"

            val canaryMonth = canaryId?.let {
                Regex("""canary-(\d{4})(\d{2})""").find(it)?.let { m ->
                    "${m.groupValues[1]}-${m.groupValues[2]}"
                }
            } ?: return PifFetchResult.Error("Failed to derive canary month id")

            val securityPatch = try {
                val bulletinHtml = URL(PIXEL_BULLETIN_URL).readText(StandardCharsets.UTF_8)
                Regex("""<td>($canaryMonth-\d{2})</td>""").find(bulletinHtml)?.groupValues?.get(1)
                    ?: "$canaryMonth-05"
            } catch (e: Exception) {
                Log.d(TAG, "Bulletin fetch failed, using estimated patch: ${e.message}")
                "$canaryMonth-05"
            }

            val pifJson = JSONObject().apply {
                put("TYPE", "user")
                put("TAGS", "release-keys")
                put("ID", id)
                put("BRAND", "google")
                put("DEVICE", pifDevice.device)
                put("FINGERPRINT", fingerprint)
                put("MANUFACTURER", "Google")
                put("MODEL", pifDevice.model)
                put("PRODUCT", pifDevice.product)
                put("RELEASE", "CANARY")
                put("SECURITY_PATCH", securityPatch)
                put("DEVICE_INITIAL_SDK_INT", initialSdkIntFor(pifDevice.device))
            }

            return PifFetchResult.Success(pifDevice.model, pifJson)
        } catch (e: Exception) {
            return PifFetchResult.Error("Failed: ${e.message}")
        }
    }

    private val PIF_BOOLEAN_FLAGS = setOf(
        "spoofBuild", "spoofProps", "spoofProvider", "spoofSignature",
        "spoofVendingBuild", "spoofVendingSdk", "DEBUG",
    )

    /**
     * Accepts either a standard PIF JSON document or a `.prop` file (e.g. `custom.pif.prop`,
     * Osm0sis PlayIntegrityFork `.prop`, or Vagelis1608 `.pif.prop`) and returns canonical JSON
     * accepted by `AttestationConfigService`.
     */
    fun normalizeImportedPif(raw: String): String {
        val cleaned = raw.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty() || cleaned.startsWith("{")) {
            return cleaned
        }

        val props = LinkedHashMap<String, String>()
        for (line in cleaned.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                continue
            }
            val eq = trimmed.indexOf('=')
            if (eq <= 0) continue
            val key = trimmed.substring(0, eq).trim()
            var value = trimmed.substring(eq + 1).trim()
            if (value.length >= 2 && (
                    (value.startsWith("\"") && value.endsWith("\"")) ||
                    (value.startsWith("'") && value.endsWith("'"))
                )) {
                value = value.substring(1, value.length - 1)
            }
            if (key.isNotEmpty() && value.isNotEmpty()) {
                props[key] = value
            }
        }

        if (props.isEmpty()) {
            throw IllegalArgumentException("Invalid PIF JSON or prop profile")
        }

        val fingerprint = props["FINGERPRINT"] ?: props["ro.build.fingerprint"]
        val hasIdentity = !fingerprint.isNullOrEmpty()
            || !props["MODEL"].isNullOrEmpty()
            || !props["DEVICE"].isNullOrEmpty()
            || !props["ro.product.device"].isNullOrEmpty()
        if (!hasIdentity) {
            throw IllegalArgumentException("Missing FINGERPRINT or device fields in PIF prop")
        }

        val json = JSONObject()
        for ((rawKey, value) in props) {
            val key = if (rawKey == "spoofVendingFinger" && !props.containsKey("spoofVendingBuild")) {
                "spoofVendingBuild"
            } else {
                rawKey
            }
            if (key in PIF_BOOLEAN_FLAGS) {
                json.put(key, value == "1" || value.equals("true", ignoreCase = true))
            } else {
                json.put(key, value)
            }
        }

        if (!fingerprint.isNullOrEmpty()) {
            if (!json.has("FINGERPRINT")) json.put("FINGERPRINT", fingerprint)
            val fpParts = fingerprint.split("/", ":")
            val fpKeys = arrayOf(
                "BRAND", "PRODUCT", "DEVICE", "RELEASE", "ID", "INCREMENTAL", "TYPE", "TAGS"
            )
            for (i in fpKeys.indices) {
                val part = fpParts.getOrNull(i)
                if (!part.isNullOrEmpty() && !json.has(fpKeys[i])) {
                    json.put(fpKeys[i], part)
                }
            }
        }

        if (!json.has("SECURITY_PATCH")) {
            props["ro.build.version.security_patch"]?.let { json.put("SECURITY_PATCH", it) }
        }
        if (!json.has("DEVICE_INITIAL_SDK_INT")) {
            val sdk = props["FIRST_API_LEVEL"]
                ?: props["*api_level"]
                ?: props["ro.product.first_api_level"]
                ?: props["ro.board.first_api_level"]
                ?: json.optString("DEVICE").takeIf { it.isNotEmpty() }?.let { initialSdkIntFor(it) }
            if (!sdk.isNullOrEmpty()) {
                json.put("DEVICE_INITIAL_SDK_INT", sdk)
            }
        }
        if (!json.has("MANUFACTURER")) {
            val brand = json.optString("BRAND")
            if (brand.equals("google", ignoreCase = true)) {
                json.put("MANUFACTURER", "Google")
            }
        }
        if (!json.has("MODEL")) {
            val dev = json.optString("DEVICE")
            DEVICE_MODEL_MAP[dev]?.let { json.put("MODEL", it) }
        }

        return json.toString()
    }

    // ---- Community (GitHub: Vagelis1608/get_the_canary_miner/betas/*) ----------------------

    private fun fetchUrlText(url: String, githubApi: Boolean = false): String {
        val conn = URL(url).openConnection().apply {
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("User-Agent", "crDroidSettings")
            if (githubApi) {
                setRequestProperty("Accept", "application/vnd.github+json")
            }
        }
        return conn.getInputStream().use {
            it.readBytes().toString(StandardCharsets.UTF_8)
        }
    }

    private fun resolveCommunityCodename(rawName: String): String {
        val lower = rawName.lowercase()
        val stripped = lower
            .removePrefix("custom.pif.")
            .removePrefix("pif.")
            .removeSuffix(".prop")
            .removeSuffix(".json")
            .removeSuffix(".pif")
            .removeSuffix("_beta")
        if (stripped in DEVICE_MODEL_MAP) return stripped
        for (codename in DEVICE_MODEL_MAP.keys) {
            if (lower == codename || lower.startsWith("${codename}_") || lower.startsWith("${codename}.")
                || lower.contains("_${codename}_") || lower.contains(".${codename}.")
                || lower.endsWith("_$codename") || lower.endsWith(".$codename")) {
                return codename
            }
        }
        return stripped
    }

    /**
     * Lists the newest beta tracks under `betas/` (newest alphabetical codename first, e.g.
     * `daifuku`, `cinnamonbun`, or future Android beta codenames). Limits probing to the
     * newest 2 tracks so we always pick the freshest build across active tracks without
     * wasting requests on obsolete tracks.
     */
    private fun discoverCommunityTracks(): List<String> {
        try {
            val arr = JSONArray(fetchUrlText(COMMUNITY_BETAS_URL, githubApi = true))
            val dirs = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                if (item.optString("type") == "dir") {
                    val name = item.optString("name").trim()
                    if (name.isNotEmpty() && !name.startsWith(".")) {
                        dirs.add(name)
                    }
                }
            }
            if (dirs.isNotEmpty()) {
                return dirs.sortedDescending().take(2)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Community GitHub tracks listing failed, using fallback: ${e.message}")
        }
        return FALLBACK_COMMUNITY_TRACKS
    }

    private fun fetchAvailableCommunityDevices(): List<PifDevice> {
        val tracks = discoverCommunityTracks()
        val deviceUrls = LinkedHashMap<String, MutableList<String>>()
        for (track in tracks) {
            try {
                val arr = JSONArray(fetchUrlText("$COMMUNITY_BETAS_URL/$track", githubApi = true))
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val type = item.optString("type")
                    val name = item.optString("name")
                    if (name.isEmpty()) continue
                    if (type == "file" && !name.endsWith(".prop", ignoreCase = true)
                        && !name.endsWith(".json", ignoreCase = true)) {
                        continue
                    }
                    val device = resolveCommunityCodename(name)
                    if (device.isEmpty()) continue
                    val sourceUrl = if (type == "file") {
                        item.optString("download_url")
                            .ifEmpty { "$COMMUNITY_RAW_BETAS_BASE/$track/$name" }
                    } else {
                        item.optString("url")
                    }
                    if (sourceUrl.isNotEmpty()) {
                        deviceUrls.getOrPut(device) { mutableListOf() }.add(sourceUrl)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Community GitHub track '$track' listing failed: ${e.message}")
            }
        }
        if (deviceUrls.isNotEmpty()) {
            return deviceUrls.entries.map { (device, urls) ->
                val model = DEVICE_MODEL_MAP[device] ?: device
                PifDevice(
                    product = "${device}_beta",
                    device = device,
                    model = model,
                    otaUrl = urls.joinToString("|"),
                )
            }
        }
        // Fallback when GitHub API is rate-limited: expose known Pixel devices via raw URL probing.
        return DEVICE_MODEL_MAP.entries.map { (device, model) ->
            PifDevice(product = "${device}_beta", device = device, model = model, otaUrl = "")
        }
    }

    private fun communityFreshnessKey(raw: String): String {
        val released = RELEASED_DATE_REGEX.find(raw)?.groupValues?.getOrNull(1) ?: "0000-00-00"
        val patch = PATCH_DATE_REGEX.find(raw)?.groupValues?.getOrNull(1) ?: "0000-00-00"
        val incremental = INCREMENTAL_REGEX.find(raw)?.groupValues?.getOrNull(1)
            ?.padStart(12, '0') ?: "000000000000"
        return "$released|$patch|$incremental"
    }

    private fun fetchCommunitySingleSource(url: String): String {
        if (url.contains(GITHUB_API_HOST)) {
            val arr = JSONArray(fetchUrlText(url, githubApi = true))
            var bestDownloadUrl: String? = null
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                if (entry.optString("type") != "file") continue
                val fname = entry.optString("name")
                val dl = entry.optString("download_url")
                if (dl.isEmpty()) continue
                if (fname.endsWith(".prop", ignoreCase = true)) {
                    bestDownloadUrl = dl
                    break
                }
                if (fname.endsWith(".json", ignoreCase = true) && bestDownloadUrl == null) {
                    bestDownloadUrl = dl
                }
            }
            if (!bestDownloadUrl.isNullOrEmpty()) {
                return fetchUrlText(bestDownloadUrl)
            }
        }
        return fetchUrlText(url)
    }

    private fun resolveCommunityRawText(pifDevice: PifDevice): String {
        val explicitUrls = pifDevice.otaUrl.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        val candidateGroups: List<List<String>> = if (explicitUrls.isNotEmpty()) {
            explicitUrls.map { listOf(it) }
        } else {
            val d = pifDevice.device
            val tracks = discoverCommunityTracks()
            tracks.map { track ->
                val base = "$COMMUNITY_RAW_BETAS_BASE/$track"
                listOf(
                    "$base/$d.pif.prop",
                    "$base/$d.prop",
                    "$base/${d}_beta.prop",
                    "$base/custom.pif.$d.prop",
                    "$base/$d/custom.pif.prop",
                    "$base/$d/pif.prop",
                    "$base/$d.json",
                    "$base/$d/pif.json",
                )
            }
        }

        var bestRaw: String? = null
        var bestKey = ""
        var lastError: Exception? = null
        for (group in candidateGroups) {
            var groupRaw: String? = null
            for (url in group) {
                try {
                    val text = fetchCommunitySingleSource(url).trim()
                    if (text.isNotEmpty()) {
                        groupRaw = text
                        break
                    }
                } catch (e: Exception) {
                    lastError = e
                }
            }
            if (groupRaw != null) {
                val key = communityFreshnessKey(groupRaw)
                if (bestRaw == null || key > bestKey) {
                    bestRaw = groupRaw
                    bestKey = key
                }
            }
        }
        return bestRaw ?: throw (lastError
            ?: IllegalStateException("No Community GitHub profile found for ${pifDevice.device}"))
    }

    private fun buildCommunityPifFromDevice(pifDevice: PifDevice): PifFetchResult {
        return try {
            val raw = resolveCommunityRawText(pifDevice).trim()
            if (raw.isEmpty()) {
                return PifFetchResult.Error("Empty Community profile for ${pifDevice.model}")
            }
            if (raw.startsWith("{")) {
                val json = JSONObject(raw)
                val fingerprint = json.optString("FINGERPRINT")
                if (fingerprint.isEmpty()) {
                    return PifFetchResult.Error("Missing FINGERPRINT in Community JSON")
                }
                val device = json.optString("DEVICE").ifEmpty { pifDevice.device }
                val model = json.optString("MODEL").ifEmpty { pifDevice.model }
                if (!json.has("DEVICE")) json.put("DEVICE", device)
                if (!json.has("MODEL")) json.put("MODEL", model)
                if (!json.has("DEVICE_INITIAL_SDK_INT")) {
                    json.put("DEVICE_INITIAL_SDK_INT", initialSdkIntFor(device))
                }
                return PifFetchResult.Success(model, json)
            }

            val props = mutableMapOf<String, String>()
            for (line in raw.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val eq = trimmed.indexOf('=')
                if (eq <= 0) continue
                val key = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    props[key] = value
                }
            }

            val fingerprint = props["FINGERPRINT"] ?: props["ro.build.fingerprint"]
                ?: return PifFetchResult.Error("Missing FINGERPRINT in Community prop")
            val fpParts = fingerprint.split("/")
            val brand = props["BRAND"] ?: fpParts.getOrNull(0) ?: "google"
            val product = props["PRODUCT"] ?: props["ro.product.name"] ?: fpParts.getOrNull(1) ?: pifDevice.product
            val device = props["DEVICE"] ?: props["ro.product.device"]
                ?: fpParts.getOrNull(2)?.substringBefore(":") ?: pifDevice.device
            val release = props["RELEASE"] ?: fpParts.getOrNull(2)?.substringAfter(":", "") ?: ""
            val buildId = props["ID"] ?: props["ro.build.id"] ?: fpParts.getOrNull(3) ?: ""
            val type = props["TYPE"] ?: fpParts.getOrNull(4)?.substringAfter(":", "user") ?: "user"
            val tags = props["TAGS"] ?: fpParts.getOrNull(5) ?: "release-keys"
            val manufacturer = props["MANUFACTURER"] ?: "Google"
            val model = props["MODEL"] ?: DEVICE_MODEL_MAP[device] ?: pifDevice.model
            val securityPatch = props["SECURITY_PATCH"] ?: props["ro.build.version.security_patch"] ?: ""
            val initialSdk = props["DEVICE_INITIAL_SDK_INT"] ?: props["ro.product.first_api_level"]
                ?: initialSdkIntFor(device)

            val pifJson = JSONObject().apply {
                put("TYPE", type)
                put("TAGS", tags)
                put("ID", buildId)
                put("BRAND", brand)
                put("DEVICE", device)
                put("FINGERPRINT", fingerprint)
                put("MANUFACTURER", manufacturer)
                put("MODEL", model)
                put("PRODUCT", product)
                put("RELEASE", release)
                put("SECURITY_PATCH", securityPatch)
                put("DEVICE_INITIAL_SDK_INT", initialSdk)
            }
            PifFetchResult.Success(model, pifJson)
        } catch (e: Exception) {
            PifFetchResult.Error("Community fetch failed for ${pifDevice.model}: ${e.message}")
        }
    }
}
