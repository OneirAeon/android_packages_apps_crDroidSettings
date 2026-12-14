/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.app.AlertDialog;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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
        action("ts_targets_edit", () -> edit("ts_targets", R.string.oa_ts_targets_edit,
                mConfig.getString("ts_targets", ""), true));
        action("ts_targets_defaults", () -> confirm(R.string.oa_ts_targets_defaults,
                R.string.oa_ts_targets_defaults_confirm, this::loadDefaultTargets));
        action("ts_add", this::chooseApplication);
        action("ts_rkp_request", () -> confirm(R.string.oa_ts_rkp_title,
                R.string.oa_ts_rkp_confirm, () -> work(() -> {
                    android.app.ActivityManager.getService().provisionDuckRkp();
                }, true)));
        findPreference("ts_rkp_enabled").setOnPreferenceChangeListener((preference, value) -> {
            save("duck_keybox_enabled", Boolean.TRUE.equals(value) ? "1" : "0");
            return false;
        });
    }

    private Map<String, String> targets() {
        Map<String, String> targets = new LinkedHashMap<>();
        for (String line : mConfig.getString("ts_targets", "").split("\n")) {
            if (line.isEmpty()) continue;
            char suffix = line.charAt(line.length() - 1);
            boolean mode = suffix == '?' || suffix == '!' || suffix == '-';
            targets.put(mode ? line.substring(0, line.length() - 1) : line,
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

    private void setTarget(String pkg, String mode) {
        Map<String, String> targets = targets();
        if (mode.equals("remove")) targets.remove(pkg);
        else targets.put(pkg, mode);
        StringBuilder text = new StringBuilder();
        targets.forEach((name, value) -> text.append(name)
                .append(value.equals("auto") ? "" : value).append('\n'));
        save("ts_targets", text.toString());
    }

    private void chooseApplication() {
        // Only package names leave this picker; server still checks every shared-UID sibling.
        android.content.pm.PackageManager pm = getActivity().getPackageManager();
        List<ApplicationInfo> apps = new ArrayList<>();
        List<CharSequence> labels = new ArrayList<>();
        work(() -> {
            apps.addAll(pm.getInstalledApplications(0));
            apps.sort(Comparator.comparing(info -> info.packageName));
            for (ApplicationInfo info : apps) {
                labels.add(info.loadLabel(pm) + "\n" + info.packageName);
            }
        }, false, () -> {
            if (getActivity().isFinishing()) return;
            showDialog(new AlertDialog.Builder(getActivity()).setTitle(R.string.oa_ts_add)
                    .setItems(labels.toArray(new CharSequence[0]), (dialog, which) ->
                            chooseMode(apps.get(which).packageName))
                    .setNegativeButton(android.R.string.cancel, null).create());
        });
    }

    private void chooseMode(String pkg) {
        showDialog(new AlertDialog.Builder(getActivity()).setTitle(pkg)
                .setItems(R.array.oa_ts_modes, (dialog, index) -> {
                    String next = getResources().getStringArray(R.array.oa_ts_mode_values)[index];
                    if (next.equals("!")) {
                        confirm(R.string.oa_ts_software_title, R.string.oa_ts_software_warning,
                                () -> setTarget(pkg, next));
                    } else if (next.equals("remove")) {
                        confirm(R.string.oa_ts_remove, R.string.oa_attestation_restart_notice,
                                () -> setTarget(pkg, next));
                    } else setTarget(pkg, next);
                }).setNegativeButton(android.R.string.cancel, null).create());
    }

    @Override
    protected void updatePreferences() {
        boolean present = mConfig.getBoolean("ts_keybox_present", false);
        boolean rkpPresentEarly = mConfig.getBoolean("duck_keybox_present", false);
        findPreference("ts_enabled").setEnabled(present || rkpPresentEarly);
        findPreference("ts_delete").setEnabled(present);
        findPreference("ts_keybox_info").setSummary(present
                ? mConfig.getString("ts_keybox_summary", "")
                : getString(R.string.oa_attestation_empty));
        String patch = mConfig.getString("ts_patch", "");
        findPreference("ts_patch").setSummary(patch.isEmpty()
                ? getString(R.string.oa_ts_patch_summary) : patch);
        // Live RKP state gates the controls: available HAL, busy stage and last error.
        Bundle duck = new Bundle();
        try {
            duck = android.app.ActivityManager.getService().getDuckRkpState();
        } catch (Exception ignored) {
            // Service not ready yet; leave the controls disabled.
        }
        boolean rkpEnabled = mConfig.getBoolean("duck_rkp_enabled", false);
        boolean rkpPresent = mConfig.getBoolean("duck_keybox_present", false);
        boolean available = duck.getBoolean("available", false);
        boolean busy = duck.getBoolean("busy", false);
        ((SwitchPreferenceCompat) findPreference("ts_rkp_enabled")).setChecked(rkpEnabled);
        findPreference("ts_rkp_enabled").setEnabled(available);
        findPreference("ts_rkp_request").setEnabled(available && rkpEnabled && !busy);
        String duckError = duck.getString("error", "");
        String duckSummary;
        if (busy) {
            duckSummary = duck.getString("stage", "idle");
        } else if (!duckError.isEmpty()) {
            duckSummary = duckError;
        } else {
            duckSummary = rkpPresent ? mConfig.getString("duck_keybox_summary", "")
                    : getString(R.string.oa_attestation_empty);
        }
        findPreference("ts_rkp_info").setSummary(duckSummary);
        PreferenceCategory category = findPreference("ts_target_list");
        category.removeAll();
        Map<String, String> targetMap = targets();
        category.setVisible(!targetMap.isEmpty());
        targetMap.forEach((pkg, mode) -> {
            Preference item = new Preference(getPrefContext());
            item.setKey("ts_target:" + pkg);
            item.setPersistent(false);
            item.setIcon(R.drawable.ic_apps);
            item.setTitle(pkg);
            String[] values = getResources().getStringArray(R.array.oa_ts_mode_values);
            int index = java.util.Arrays.asList(values).indexOf(mode);
            item.setSummary(getResources().getStringArray(R.array.oa_ts_modes)[index]);
            item.setOnPreferenceClickListener(preference -> {
                chooseMode(pkg);
                return true;
            });
            category.addPreference(item);
        });
    }
}
