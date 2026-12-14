/*
 * Copyright (C) 2026 OneirAeon
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.crdroid.settings.fragments.misc;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.internal.util.crdroid.HideAppListUtils;
import com.android.internal.util.crdroid.HideDeveloperStatusUtils;
import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settings.spa.preference.ComposePreference;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.ui.ExpressiveHeaders;
import com.crdroid.settings.ui.ExpressivePreferenceFragment;

import org.json.JSONObject;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SearchIndexable
public class IntegrityHub extends ExpressivePreferenceFragment {

    private final ExecutorService mWorker = Executors.newSingleThreadExecutor();
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private boolean mDestroyed;

    private final ExpressiveHeaders.IntegrityBannerState mBannerState =
            new ExpressiveHeaders.IntegrityBannerState();
    private ComposePreference mBannerPref;
    private Preference mPifPref;
    private Preference mTsPref;
    private Preference mGpPref;
    private Preference mHideDevPref;
    private Preference mHideAppListPref;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.crdroid_settings_integrity);

        mBannerPref = findPreference("integrity_status_banner");
        mPifPref = findPreference("oa_pif_settings");
        mTsPref = findPreference("oa_ts_settings");
        mGpPref = findPreference("oa_gp_settings");
        mHideDevPref = findPreference("hide_developer_status");
        mHideAppListPref = findPreference("hide_applist");

        if (mBannerPref != null) {
            ExpressiveHeaders.bindIntegrityBanner(mBannerPref, mBannerState);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshStatus();
    }

    @Override
    public void onDestroy() {
        mDestroyed = true;
        mWorker.shutdown();
        super.onDestroy();
    }

    private void refreshStatus() {
        Context ctx = getContext();
        if (ctx == null || mDestroyed) return;
        final Context appCtx = ctx.getApplicationContext();

        mWorker.execute(() -> {
            Bundle config = null;
            try {
                config = ActivityManager.getService().getAttestationConfig();
            } catch (Exception ignored) {
            }
            boolean pifAuto = false;
            try {
                pifAuto = PifAutoRefresh.INSTANCE.isEnabled(appCtx);
            } catch (Exception ignored) {
            }
            int hideDevCount = 0;
            try {
                Set<String> apps = HideDeveloperStatusUtils.getApps(appCtx);
                hideDevCount = apps != null ? apps.size() : 0;
            } catch (Exception ignored) {
            }
            int hideAppCount = 0;
            try {
                Set<String> apps = HideAppListUtils.getApps(appCtx);
                hideAppCount = apps != null ? apps.size() : 0;
            } catch (Exception ignored) {
            }

            final Bundle cfg = config;
            final boolean autoRefresh = pifAuto;
            final int devCount = hideDevCount;
            final int appCount = hideAppCount;

            mMain.post(() -> {
                if (mDestroyed || !isAdded()) return;
                applyLiveSummaries(cfg, autoRefresh, devCount, appCount);
            });
        });
    }

    private void applyLiveSummaries(Bundle cfg, boolean autoRefresh, int devCount, int appCount) {
        boolean pifOn = cfg != null && cfg.getBoolean("pif_enabled", false);
        boolean tsOn = cfg != null && cfg.getBoolean("ts_enabled", false);
        boolean gpOn = cfg != null && cfg.getBoolean("gameprops_enabled", false);

        int tsTargets = countLines(cfg != null ? cfg.getString("ts_targets", "") : "");
        boolean hasKeybox = cfg != null && cfg.getBoolean("ts_keybox_present", false);
        int gpGames = countGamePropsEntries(cfg != null ? cfg.getString("gameprops_config", "") : "");

        mBannerState.update(pifOn, tsOn, tsTargets, gpOn);

        if (mPifPref != null) {
            if (!pifOn) {
                mPifPref.setSummary(R.string.cr_revamp_integrity_pif_disabled);
            } else if (autoRefresh) {
                mPifPref.setSummary(R.string.cr_revamp_integrity_pif_auto_on);
            } else {
                mPifPref.setSummary(R.string.cr_revamp_integrity_pif_auto_off);
            }
        }

        if (mTsPref != null) {
            if (!tsOn) {
                mTsPref.setSummary(R.string.cr_revamp_integrity_ts_disabled);
            } else if (hasKeybox) {
                mTsPref.setSummary(getString(R.string.cr_revamp_integrity_ts_summary, tsTargets));
            } else {
                mTsPref.setSummary(getString(R.string.cr_revamp_integrity_ts_nokeybox, tsTargets));
            }
        }

        if (mGpPref != null) {
            if (gpOn && gpGames > 0) {
                mGpPref.setSummary(getString(R.string.cr_revamp_integrity_gp_active, gpGames));
            } else {
                mGpPref.setSummary(R.string.cr_revamp_integrity_gp_disabled);
            }
        }

        if (mHideDevPref != null) {
            if (devCount > 0) {
                mHideDevPref.setSummary(
                        getString(R.string.cr_revamp_integrity_apps_selected, devCount));
            } else {
                mHideDevPref.setSummary(R.string.cr_revamp_integrity_apps_none);
            }
        }

        if (mHideAppListPref != null) {
            if (appCount > 0) {
                mHideAppListPref.setSummary(
                        getString(R.string.cr_revamp_integrity_apps_hidden, appCount));
            } else {
                mHideAppListPref.setSummary(R.string.cr_revamp_integrity_apps_none);
            }
        }
    }

    private static int countLines(String raw) {
        if (raw == null || raw.isEmpty()) return 0;
        int count = 0;
        for (String line : raw.split("\n")) {
            if (!line.trim().isEmpty()) count++;
        }
        return count;
    }

    private static int countGamePropsEntries(String raw) {
        if (raw == null || raw.isEmpty()) return 0;
        try {
            JSONObject obj = new JSONObject(raw);
            JSONObject games = obj.optJSONObject("games");
            return games != null ? games.length() : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.crdroid_settings_integrity);
}
