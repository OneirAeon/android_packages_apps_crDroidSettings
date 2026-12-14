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

package com.crdroid.settings.fragments.statusbar;

import android.content.ContentResolver;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settings.spa.preference.ComposePreference;
import com.android.settingslib.search.SearchIndexable;

import com.crdroid.settings.preferences.SystemSettingListPreference;
import com.crdroid.settings.ui.ExpressiveHeaders;
import com.crdroid.settings.ui.ExpressivePreferenceFragment;

import lineageos.providers.LineageSettings;

@SearchIndexable
public class StatusBarBattery extends ExpressivePreferenceFragment
        implements Preference.OnPreferenceChangeListener {

    private static final String KEY_STATUS_BAR_SHOW_BATTERY_PERCENT = "status_bar_show_battery_percent";
    private static final String KEY_STATUS_BAR_BATTERY_STYLE = "status_bar_battery_style";
    private static final String KEY_STATUS_BAR_BATTERY_TEXT_CHARGING = "status_bar_battery_text_charging";

    private static final int BATTERY_STYLE_PORTRAIT = 0;
    private static final int BATTERY_STYLE_TEXT = 4;
    private static final int BATTERY_STYLE_HIDDEN = 5;

    private final ExpressiveHeaders.StatusBarPreviewState mPreviewState =
            new ExpressiveHeaders.StatusBarPreviewState();

    private SystemSettingListPreference mBatteryStyle;
    private SystemSettingListPreference mBatteryPercent;
    private SwitchPreferenceCompat mBatteryTextCharging;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.status_bar_battery);

        ComposePreference previewPref = findPreference("statusbar_battery_live_preview");
        if (previewPref != null) {
            ExpressiveHeaders.bindStatusBarPreview(previewPref, mPreviewState);
        }

        int batterystyle = Settings.System.getIntForUser(getContentResolver(),
                Settings.System.STATUS_BAR_BATTERY_STYLE, BATTERY_STYLE_PORTRAIT,
                UserHandle.USER_CURRENT);
        int batterypercent = Settings.System.getIntForUser(getContentResolver(),
                Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT, 0, UserHandle.USER_CURRENT);

        mBatteryStyle = findPreference(KEY_STATUS_BAR_BATTERY_STYLE);
        if (mBatteryStyle != null) {
            mBatteryStyle.setOnPreferenceChangeListener(this);
        }

        mBatteryPercent = findPreference(KEY_STATUS_BAR_SHOW_BATTERY_PERCENT);
        if (mBatteryPercent != null) {
            mBatteryPercent.setEnabled(
                    batterystyle != BATTERY_STYLE_TEXT && batterystyle != BATTERY_STYLE_HIDDEN);
            mBatteryPercent.setOnPreferenceChangeListener(this);
        }

        mBatteryTextCharging = findPreference(KEY_STATUS_BAR_BATTERY_TEXT_CHARGING);
        if (mBatteryTextCharging != null) {
            mBatteryTextCharging.setEnabled(batterystyle == BATTERY_STYLE_HIDDEN
                    || (batterystyle != BATTERY_STYLE_TEXT && batterypercent != 2));
        }

        refreshPreview(batterystyle, batterypercent);
    }

    @Override
    public void onResume() {
        super.onResume();
        ContentResolver resolver = getContentResolver();
        int style = Settings.System.getIntForUser(resolver,
                Settings.System.STATUS_BAR_BATTERY_STYLE, BATTERY_STYLE_PORTRAIT,
                UserHandle.USER_CURRENT);
        int percent = Settings.System.getIntForUser(resolver,
                Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT, 0, UserHandle.USER_CURRENT);
        refreshPreview(style, percent);
    }

    private void refreshPreview(int batteryStyle, int batteryPercent) {
        ContentResolver resolver = getContentResolver();
        int clockPos = LineageSettings.System.getIntForUser(resolver,
                LineageSettings.System.STATUS_BAR_CLOCK, 2, UserHandle.USER_CURRENT);
        boolean seconds = Settings.System.getIntForUser(resolver,
                Settings.System.STATUS_BAR_CLOCK_SECONDS, 0, UserHandle.USER_CURRENT) == 1;
        boolean traffic = Settings.System.getIntForUser(resolver,
                Settings.System.NETWORK_TRAFFIC_ENABLED, 0, UserHandle.USER_CURRENT) == 1;
        mPreviewState.update(clockPos, seconds, batteryStyle, batteryPercent, traffic);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        ContentResolver resolver = getContentResolver();
        if (preference == mBatteryStyle) {
            int value = Integer.parseInt((String) newValue);
            int batterypercent = Settings.System.getIntForUser(resolver,
                    Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT, 0, UserHandle.USER_CURRENT);
            if (mBatteryPercent != null) {
                mBatteryPercent.setEnabled(
                        value != BATTERY_STYLE_TEXT && value != BATTERY_STYLE_HIDDEN);
            }
            if (mBatteryTextCharging != null) {
                mBatteryTextCharging.setEnabled(value == BATTERY_STYLE_HIDDEN
                        || (value != BATTERY_STYLE_TEXT && batterypercent != 2));
            }
            refreshPreview(value, batterypercent);
            return true;
        } else if (preference == mBatteryPercent) {
            int value = Integer.parseInt((String) newValue);
            int batterystyle = Settings.System.getIntForUser(resolver,
                    Settings.System.STATUS_BAR_BATTERY_STYLE, BATTERY_STYLE_PORTRAIT,
                    UserHandle.USER_CURRENT);
            if (mBatteryTextCharging != null) {
                mBatteryTextCharging.setEnabled(batterystyle == BATTERY_STYLE_HIDDEN
                        || (batterystyle != BATTERY_STYLE_TEXT && value != 2));
            }
            refreshPreview(batterystyle, value);
            return true;
        }
        return false;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.status_bar_battery);
}
