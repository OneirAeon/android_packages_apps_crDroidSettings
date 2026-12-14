/*
 * Copyright (C) 2016-2024 crDroid Android Project
 * Copyright (C) 2026 OneirAeon
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.crdroid.settings.fragments;

import android.content.ContentResolver;
import android.content.Context;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settings.spa.preference.ComposePreference;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.fragments.statusbar.BatteryBar;
import com.crdroid.settings.fragments.statusbar.Clock;
import com.crdroid.settings.fragments.statusbar.NetworkTrafficSettings;
import com.crdroid.settings.ui.ExpressiveHeaders;
import com.crdroid.settings.ui.ExpressivePreferenceFragment;

import lineageos.preference.LineageSystemSettingListPreference;
import lineageos.providers.LineageSettings;

@SearchIndexable
public class StatusBar extends ExpressivePreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    public static final String TAG = "StatusBar";

    private static final String QUICK_PULLDOWN = "qs_quick_pulldown";
    private static final int PULLDOWN_DIR_NONE = 0;
    private static final int PULLDOWN_DIR_RIGHT = 1;
    private static final int PULLDOWN_DIR_LEFT = 2;
    private static final int PULLDOWN_DIR_ALWAYS = 3;
    private static final int BATTERY_STYLE_PORTRAIT = 0;

    private final ExpressiveHeaders.StatusBarPreviewState mPreviewState =
            new ExpressiveHeaders.StatusBarPreviewState();

    private LineageSystemSettingListPreference mQuickPulldown;
    private Preference mClockPref;
    private Preference mBatteryPref;
    private Preference mTrafficPref;

    @Override
    protected boolean supportsCategoryReset() {
        return true;
    }

    @Override
    protected void onResetCategory(@NonNull Context context) {
        reset(context);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.crdroid_settings_statusbar);

        ComposePreference previewPref = findPreference("statusbar_live_preview");
        if (previewPref != null) {
            ExpressiveHeaders.bindStatusBarPreview(previewPref, mPreviewState);
        }

        mClockPref = findPreference("clock");
        mBatteryPref = findPreference("statusbar_battery");
        mTrafficPref = findPreference("network_traffic_settings");

        mQuickPulldown = findPreference(QUICK_PULLDOWN);
        if (mQuickPulldown != null) {
            mQuickPulldown.setOnPreferenceChangeListener(this);
            updateQuickPulldownSummary(mQuickPulldown.getIntValue(0));
            if (getResources().getConfiguration().getLayoutDirection()
                    == View.LAYOUT_DIRECTION_RTL) {
                mQuickPulldown.setEntries(R.array.status_bar_quick_qs_pulldown_entries_rtl);
                mQuickPulldown.setEntryValues(R.array.status_bar_quick_qs_pulldown_values_rtl);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshPreviewAndSummaries();
    }

    private void refreshPreviewAndSummaries() {
        if (!isAdded() || getContext() == null) return;
        ContentResolver resolver = getContentResolver();

        int clockPos = LineageSettings.System.getIntForUser(resolver,
                LineageSettings.System.STATUS_BAR_CLOCK, 2, UserHandle.USER_CURRENT);
        boolean showSeconds = Settings.System.getIntForUser(resolver,
                Settings.System.STATUS_BAR_CLOCK_SECONDS, 0, UserHandle.USER_CURRENT) == 1;
        int batteryStyle = Settings.System.getIntForUser(resolver,
                Settings.System.STATUS_BAR_BATTERY_STYLE, BATTERY_STYLE_PORTRAIT,
                UserHandle.USER_CURRENT);
        int batteryPercent = Settings.System.getIntForUser(resolver,
                Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT, 0, UserHandle.USER_CURRENT);
        boolean trafficOn = Settings.System.getIntForUser(resolver,
                Settings.System.NETWORK_TRAFFIC_ENABLED, 0, UserHandle.USER_CURRENT) == 1;

        mPreviewState.update(clockPos, showSeconds, batteryStyle, batteryPercent, trafficOn);

        if (mClockPref != null) {
            String posLabel = lookupArrayLabel(
                    R.array.status_bar_clock_position_entries,
                    R.array.status_bar_clock_position_values,
                    String.valueOf(clockPos));
            String hourLabel = getString(DateFormat.is24HourFormat(getContext())
                    ? R.string.cr_revamp_sb_clock_24h
                    : R.string.cr_revamp_sb_clock_12h);
            StringBuilder sb = new StringBuilder();
            if (!posLabel.isEmpty()) sb.append(posLabel).append(" • ");
            sb.append(hourLabel);
            if (showSeconds) {
                sb.append(" • ").append(getString(R.string.cr_revamp_sb_clock_seconds_on));
            }
            mClockPref.setSummary(sb.toString());
        }

        if (mBatteryPref != null) {
            String styleLabel = lookupArrayLabel(
                    R.array.status_bar_battery_style_entries,
                    R.array.status_bar_battery_style_values,
                    String.valueOf(batteryStyle));
            String percentLabel = lookupArrayLabel(
                    R.array.status_bar_battery_percent_entries,
                    R.array.status_bar_battery_percent_values,
                    String.valueOf(batteryPercent));
            if (batteryStyle == 4 || batteryStyle == 5 || percentLabel.isEmpty()) {
                mBatteryPref.setSummary(styleLabel);
            } else {
                mBatteryPref.setSummary(styleLabel + " • " + percentLabel);
            }
        }

        if (mTrafficPref != null) {
            mTrafficPref.setSummary(trafficOn
                    ? R.string.cr_revamp_sb_traffic_active
                    : R.string.cr_revamp_sb_traffic_hidden);
        }
    }

    private String lookupArrayLabel(int entriesRes, int valuesRes, String value) {
        String[] entries = getResources().getStringArray(entriesRes);
        String[] values = getResources().getStringArray(valuesRes);
        for (int i = 0; i < values.length && i < entries.length; i++) {
            if (values[i].equals(value)) {
                return entries[i];
            }
        }
        return "";
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mQuickPulldown) {
            int value = Integer.parseInt((String) newValue);
            updateQuickPulldownSummary(value);
            return true;
        }
        return false;
    }

    public static void reset(Context mContext) {
        ContentResolver resolver = mContext.getContentResolver();

        LineageSettings.System.putIntForUser(resolver,
                LineageSettings.System.DOUBLE_TAP_SLEEP_GESTURE, 1, UserHandle.USER_CURRENT);
        LineageSettings.System.putIntForUser(resolver,
                LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN, 0, UserHandle.USER_CURRENT);
        LineageSettings.System.putIntForUser(resolver,
                LineageSettings.System.STATUS_BAR_CLOCK, 2, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.ENABLE_CAMERA_PRIVACY_INDICATOR, 1, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.ENABLE_LOCATION_PRIVACY_INDICATOR, 1, UserHandle.USER_CURRENT);
        Settings.Secure.putIntForUser(resolver,
                Settings.Secure.ENABLE_PROJECTION_PRIVACY_INDICATOR, 1, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.BLUETOOTH_SHOW_BATTERY, 1, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_BATTERY_STYLE, BATTERY_STYLE_PORTRAIT, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_BATTERY_TEXT_CHARGING, 1, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUSBAR_COLORED_ICONS, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUSBAR_EXTRA_PADDING_START, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUSBAR_EXTRA_PADDING_TOP, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUSBAR_EXTRA_PADDING_END, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUSBAR_NOTIF_COUNT, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_LOGO, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_LOGO_POSITION, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_LOGO_STYLE, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.STATUS_BAR_BRIGHTNESS_CONTROL, 0, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.DATA_DISABLED_ICON, 1, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.WIFI_STANDARD_ICON, 0, UserHandle.USER_CURRENT);

        BatteryBar.reset(mContext);
        Clock.reset(mContext);
        NetworkTrafficSettings.reset(mContext);
    }

    private void updateQuickPulldownSummary(int value) {
        String summary = "";
        switch (value) {
            case PULLDOWN_DIR_NONE:
                summary = getResources().getString(
                        R.string.status_bar_quick_qs_pulldown_off);
                break;
            case PULLDOWN_DIR_ALWAYS:
                summary = getResources().getString(
                        R.string.status_bar_quick_qs_pulldown_always);
                break;
            case PULLDOWN_DIR_LEFT:
            case PULLDOWN_DIR_RIGHT:
                summary = getResources().getString(
                        R.string.status_bar_quick_qs_pulldown_summary,
                        getResources().getString(value == PULLDOWN_DIR_LEFT
                                ? R.string.status_bar_quick_qs_pulldown_summary_left
                                : R.string.status_bar_quick_qs_pulldown_summary_right));
                break;
        }
        mQuickPulldown.setSummary(summary);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.crdroid_settings_statusbar);
}
