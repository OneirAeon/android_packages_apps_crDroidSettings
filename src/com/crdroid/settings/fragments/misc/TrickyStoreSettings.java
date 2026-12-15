/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.os.Bundle;

import com.android.settings.R;

import java.util.LinkedHashMap;
import java.util.Map;

public class TrickyStoreSettings extends AttestationSettings {
    private static final String[] DEFAULT_TARGETS = {
            // GMS and friends, AUTO mode
            "com.android.vending",
            "com.google.android.gsf",
            "com.google.android.gms",
            "com.google.android.contactkeys",
            "com.google.android.ims",
            "com.google.android.safetycore",
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user",
            // Cert generation
            "com.revolut.revolut!",
            // Key attestation checkers, leaf hack
            "io.github.qwq233.keyattestation?",
            "io.github.vvb2060.keyattestation?",
            "io.github.vvb2060.mahoshojo?",
            "icu.nullptr.nativetest?",
            "com.reveny.nativecheck?",
            "com.zhenxi.hunter?",
            "com.android.nativetest?",
            "io.liankong.riskdetector?",
            "luna.safe.luna?",
            "com.eltavine.duckdetector?",
            "com.rem01gaming.disclosure?",
            "wu.keyChain.test?",
            "com.kikyps.crackme?",
            "com.chunqiunativecheck?"
    };

    @Override protected int xmlResource() { return R.xml.oa_ts_settings; }
    @Override protected String enableKey() { return "ts_enabled"; }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        action("ts_import", () -> pick("ts_keybox"));
        action("ts_delete", () -> confirm(R.string.oa_ts_delete, R.string.oa_ts_delete_confirm,
                () -> save("ts_keybox", "")));
        action("ts_patch", () -> edit("ts_patch", R.string.oa_ts_patch,
                mConfig.getString("ts_patch", ""), false));
        action("ts_targets_import", () -> pick("ts_targets"));
        action("ts_targets_export", this::exportTargets);
        action("ts_targets_defaults", () -> confirm(R.string.oa_ts_targets_defaults,
                R.string.oa_ts_targets_defaults_confirm, this::loadDefaultTargets));
    }

    private Map<String, String> targets() {
        Map<String, String> targets = new LinkedHashMap<>();
        for (String line : mConfig.getString("ts_targets", "").split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            char suffix = trimmed.charAt(trimmed.length() - 1);
            boolean mode = suffix == '?' || suffix == '!' || suffix == '-';
            targets.put(mode ? trimmed.substring(0, trimmed.length() - 1) : trimmed,
                    mode ? String.valueOf(suffix) : "auto");
        }
        return targets;
    }

    private void loadDefaultTargets() {
        Map<String, String> targets = targets();
        for (String entry : DEFAULT_TARGETS) {
            char suffix = entry.charAt(entry.length() - 1);
            boolean hasMode = suffix == '?' || suffix == '!' || suffix == '-';
            String pkg = hasMode ? entry.substring(0, entry.length() - 1) : entry;
            String mode = hasMode ? String.valueOf(suffix) : "auto";
            targets.putIfAbsent(pkg, mode);
        }
        StringBuilder text = new StringBuilder();
        targets.forEach((name, value) -> text.append(name)
                .append(value.equals("auto") ? "" : value).append('\n'));
        save("ts_targets", text.toString());
    }

    @Override
    protected void updatePreferences() {
        boolean present = mConfig.getBoolean("ts_keybox_present", false);
        findPreference("ts_enabled").setEnabled(present);
        findPreference("ts_delete").setEnabled(present);
        findPreference("ts_keybox_info").setSummary(present
                ? mConfig.getString("ts_keybox_summary", "")
                : getString(R.string.oa_attestation_empty));
        String patch = mConfig.getString("ts_patch", "");
        findPreference("ts_patch").setSummary(patch.isEmpty()
                ? getString(R.string.oa_ts_patch_summary) : patch);
        int count = targets().size();
        findPreference("ts_manage_targets").setSummary(count > 0
                ? getString(R.string.oa_ts_manage_targets_summary, count)
                : getString(R.string.oa_attestation_empty));
    }
}
