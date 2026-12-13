/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.app.ActivityManager;
import android.content.pm.IPackageDataObserver;
import android.os.Bundle;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;

import org.json.JSONException;
import org.json.JSONObject;

public class PlayIntegritySettings extends AttestationSettings {
    private static final String[] FLAGS = {"spoofBuild", "spoofProps", "spoofProvider",
            "spoofSignature", "spoofVendingBuild", "spoofVendingSdk"};
    private static final boolean[] DEFAULTS = {true, true, false, false, true, false};

    @Override protected int xmlResource() { return R.xml.oa_pif_settings; }
    @Override protected String enableKey() { return "pif_enabled"; }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        action("pif_import", () -> pick("pif_config"));
        action("pif_edit", () -> edit("pif_config", R.string.oa_pif_edit,
                mConfig.getString("pif_config", ""), true));
        action("pif_delete", () -> confirm(R.string.oa_pif_delete,
                R.string.oa_pif_delete_confirm, () -> save("pif_config", "")));
        action("pif_reset", () -> confirm(R.string.oa_pif_reset,
                R.string.oa_attestation_restart_notice, () -> {
                    JSONObject profile = profile();
                    try {
                        for (int i = 0; i < FLAGS.length; i++) profile.put(FLAGS[i], DEFAULTS[i]);
                    } catch (JSONException e) {
                        throw new IllegalStateException(e);
                    }
                    save("pif_config", profile.toString());
                }));
        final ActivityManager am = getActivity().getApplicationContext()
                .getSystemService(ActivityManager.class);
        action("pif_wipe", () -> confirm(R.string.oa_pif_wipe, R.string.oa_pif_wipe_confirm,
                () -> work(() -> {
                    CompletableFuture<Boolean> result = new CompletableFuture<>();
                    if (!am.clearApplicationUserData("com.android.vending",
                            new IPackageDataObserver.Stub() {
                                @Override
                                public void onRemoveCompleted(String pkg, boolean succeeded) {
                                    result.complete(succeeded);
                                }
                            }) || !result.get(30, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("App data clearing failed");
                    }
                }, true)));
        for (String flag : FLAGS) {
            findPreference(flag).setOnPreferenceChangeListener((preference, value) -> {
                JSONObject profile = profile();
                try {
                    profile.put(flag, (Boolean) value);
                    save("pif_config", profile.toString());
                } catch (JSONException e) {
                    throw new IllegalStateException(e);
                }
                return false;
            });
        }
        SwitchPreferenceCompat autoRefresh = findPreference("pif_auto_refresh");
        autoRefresh.setChecked(PifAutoRefresh.INSTANCE.isEnabled(getActivity()));
        autoRefresh.setOnPreferenceChangeListener((preference, value) -> {
            PifAutoRefresh.INSTANCE.setEnabled(getActivity(), (Boolean) value);
            autoRefresh.setChecked((Boolean) value);
            return false;
        });
        PifAutoRefresh.INSTANCE.sync(getActivity());
    }

    private JSONObject profile() {
        try {
            return new JSONObject(mConfig.getString("pif_config", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    @Override
    protected void updatePreferences() {
        boolean present = !mConfig.getString("pif_config", "").isEmpty();
        findPreference("pif_enabled").setEnabled(present);
        ((SwitchPreferenceCompat) findPreference("pif_auto_refresh")).setChecked(
                PifAutoRefresh.INSTANCE.isEnabled(getActivity()));
        findPreference("pif_delete").setEnabled(present);
        findPreference("pif_reset").setEnabled(present);
        JSONObject profile = profile();
        String summary = profile.optString("MODEL", "");
        String fingerprint = profile.optString("FINGERPRINT", "");
        if (!fingerprint.isEmpty()) summary += (summary.isEmpty() ? "" : "\n") + fingerprint;
        findPreference("pif_profile").setSummary(summary.isEmpty()
                ? getString(present ? R.string.oa_pif_profile_present : R.string.oa_attestation_empty)
                : summary);
        for (int i = 0; i < FLAGS.length; i++) {
            SwitchPreferenceCompat toggle = findPreference(FLAGS[i]);
            String value = profile.optString(FLAGS[i], Boolean.toString(DEFAULTS[i]));
            toggle.setChecked(value.equals("1") || value.equalsIgnoreCase("true"));
            toggle.setEnabled(present);
        }
    }
}
