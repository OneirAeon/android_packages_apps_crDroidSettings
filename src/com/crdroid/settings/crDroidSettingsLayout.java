/*
 * Copyright (C) 2017-2024 crDroid Android Project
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

package com.crdroid.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;

import com.crdroid.settings.fragments.Buttons;
import com.crdroid.settings.fragments.LockScreen;
import com.crdroid.settings.fragments.Miscellaneous;
import com.crdroid.settings.fragments.Navigation;
import com.crdroid.settings.fragments.Notifications;
import com.crdroid.settings.fragments.QuickSettings;
import com.crdroid.settings.fragments.Sound;
import com.crdroid.settings.fragments.StatusBar;
import com.crdroid.settings.fragments.UserInterface;
import com.crdroid.settings.ui.CrDroidLauncher;
import com.crdroid.settings.ui.ExpressivePalette;

public class crDroidSettingsLayout extends SettingsPreferenceFragment {

    private static final String TAG = "crDroidSettingsLayout";
    private View mHostAppBar;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(false);
        Activity activity = getActivity();
        if (activity != null) {
            activity.setTitle(R.string.crdroid_settings_title);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        Context ctx = requireContext();
        return CrDroidLauncher.createHomeView(ctx, () -> showResetAllDialog(getActivity()));
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Activity activity = getActivity();
        if (activity != null) {
            // Hide Settings host CollapsingToolbar so the custom M3 Expressive header
            // renders cleanly without a double title bar.
            mHostAppBar = activity.findViewById(R.id.app_bar);
            if (mHostAppBar != null) {
                mHostAppBar.setVisibility(View.GONE);
            }
            int pageBg = ExpressivePalette.pageBackground(activity);
            view.setBackgroundColor(pageBg);
            if (activity.getWindow() != null) {
                activity.getWindow().setStatusBarColor(pageBg);
                activity.getWindow().setNavigationBarColor(pageBg);
            }
        }

        // When the host CollapsingToolbar is hidden, content_frame starts at y=0 behind
        // the status bar. Measure exact screen overlap so we pad only what is needed
        // (zero clipping in SubSettings, zero double-padding in fitsSystemWindows layouts).
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            applyStatusBarInset(v, insets);
            return insets;
        });
        view.addOnLayoutChangeListener((v, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) ->
                applyStatusBarInset(v, ViewCompat.getRootWindowInsets(v)));
        view.post(() -> applyStatusBarInset(view, ViewCompat.getRootWindowInsets(view)));
    }

    private void applyStatusBarInset(@NonNull View v, @Nullable WindowInsetsCompat insets) {
        int statusBarTop = insets != null
                ? insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                : 0;
        if (statusBarTop == 0) {
            int resId = v.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                statusBarTop = v.getResources().getDimensionPixelSize(resId);
            }
        }
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        int neededTop = Math.max(0, statusBarTop - loc[1]);
        if (v.getPaddingTop() != neededTop) {
            v.setPadding(v.getPaddingLeft(), neededTop, v.getPaddingRight(), v.getPaddingBottom());
        }
    }

    @Override
    public void onDestroyView() {
        if (mHostAppBar != null) {
            mHostAppBar.setVisibility(View.VISIBLE);
            mHostAppBar = null;
        }
        super.onDestroyView();
    }

    public void resetAll(Context context) {
        if (context == null) return;
        new ResetAllTask(context.getApplicationContext()).execute();
    }

    public void showResetAllDialog(Context context) {
        if (context == null) return;
        new AlertDialog.Builder(context)
                .setTitle(R.string.reset_settings_title)
                .setMessage(R.string.reset_settings_message)
                .setPositiveButton(R.string.ok, (dialog, id) -> resetAll(context))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private class ResetAllTask extends AsyncTask<Void, Void, Void> {
        private final Context rContext;

        ResetAllTask(Context context) {
            super();
            rContext = context;
        }

        @Override
        protected Void doInBackground(Void... params) {
            Buttons.reset(rContext);
            LockScreen.reset(rContext);
            Miscellaneous.reset(rContext);
            Navigation.reset(rContext);
            Notifications.reset(rContext);
            QuickSettings.reset(rContext);
            Sound.reset(rContext);
            StatusBar.reset(rContext);
            UserInterface.reset(rContext);
            return null;
        }

        @Override
        protected void onPostExecute(Void result) {
            if (isAdded() && getActivity() != null) {
                getActivity().recreate();
            }
        }
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }
}
