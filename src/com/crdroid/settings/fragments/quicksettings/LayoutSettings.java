/*
 * Copyright (C) 2024 crDroid Android Project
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
package com.crdroid.settings.fragments.quicksettings;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.ApplicationExitInfo;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.crdroid.settings.preferences.CustomSeekBarPreference;
import com.crdroid.settings.ui.ExpressivePreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import java.util.List;

@SearchIndexable
public class LayoutSettings extends ExpressivePreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    public static final String TAG = "LayoutSettings";

    private static final String KEY_QS_SPLIT_SHADE_LANDSCAPE = "qs_split_shade_landscape";
    private static final String KEY_QS_COLUMNS_LANDSCAPE = "qs_layout_columns_landscape";

    private SwitchPreferenceCompat mSplitShadePref;
    private CustomSeekBarPreference mLandscapeColsPref;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.qs_layout_settings);

        mSplitShadePref = findPreference(KEY_QS_SPLIT_SHADE_LANDSCAPE);
        mLandscapeColsPref = findPreference(KEY_QS_COLUMNS_LANDSCAPE);
        if (mSplitShadePref != null) {
            mSplitShadePref.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mSplitShadePref) {
            boolean enabled = (Boolean) newValue;
            Context ctx = getContext();
            if (ctx != null) {
                ContentResolver resolver = ctx.getContentResolver();
                int currentCols = Settings.System.getIntForUser(resolver,
                        Settings.System.QS_LAYOUT_COLUMNS_LANDSCAPE,
                        enabled ? 4 : 2, UserHandle.USER_CURRENT);
                if (enabled && currentCols == 4) {
                    Settings.System.putIntForUser(resolver,
                            Settings.System.QS_LAYOUT_COLUMNS_LANDSCAPE,
                            2, UserHandle.USER_CURRENT);
                    if (mLandscapeColsPref != null) {
                        mLandscapeColsPref.setValue(2);
                    }
                } else if (!enabled && currentCols == 2) {
                    Settings.System.putIntForUser(resolver,
                            Settings.System.QS_LAYOUT_COLUMNS_LANDSCAPE,
                            4, UserHandle.USER_CURRENT);
                    if (mLandscapeColsPref != null) {
                        mLandscapeColsPref.setValue(4);
                    }
                }
                showSystemUiRestartDialog(ctx);
            }
            return true;
        }
        return false;
    }

    private void showSystemUiRestartDialog(Context ctx) {
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.systemui_restart_title)
                .setMessage(R.string.systemui_restart_message)
                .setPositiveButton(R.string.systemui_restart_now, (dialog, which) -> {
                    try {
                        ApplicationInfo ai = ctx.getPackageManager()
                                .getApplicationInfo("com.android.systemui", 0);
                        ActivityManager.getService().killApplication(
                                "com.android.systemui",
                                UserHandle.getAppId(ai.uid),
                                UserHandle.USER_ALL,
                                "qs_split_shade_landscape",
                                ApplicationExitInfo.REASON_USER_REQUESTED);
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    public static void reset(Context mContext) {
        ContentResolver resolver = mContext.getContentResolver();
        Settings.System.putIntForUser(resolver,
                Settings.System.QS_SPLIT_SHADE_LANDSCAPE, 1, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.QS_LAYOUT_COLUMNS, 2, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.QS_LAYOUT_COLUMNS_LANDSCAPE, 2, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.QS_LAYOUT_ROWS, 4, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.QS_LAYOUT_ROWS_LANDSCAPE, 2, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.QQS_LAYOUT_ROWS, 2, UserHandle.USER_CURRENT);
        Settings.System.putIntForUser(resolver,
                Settings.System.QQS_LAYOUT_ROWS_LANDSCAPE, 1, UserHandle.USER_CURRENT);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    /**
     * For search
     */
    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.qs_layout_settings) {

                @Override
                public List<String> getNonIndexableKeys(Context context) {
                    List<String> keys = super.getNonIndexableKeys(context);

                    return keys;
                }
            };
}
