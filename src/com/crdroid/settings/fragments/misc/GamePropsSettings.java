/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;

import com.android.settings.R;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

public class GamePropsSettings extends AttestationSettings {
    @Override protected int xmlResource() { return R.xml.oa_gameprops_settings; }
    @Override protected String enableKey() { return "gameprops_enabled"; }

    @Override
    protected void onEnableToggle(boolean enabled) {
        if (enabled && mConfig.getString("gameprops_config", "").isEmpty()) {
            work(() -> {
                ActivityManager.getService().setAttestationConfig(
                        "gameprops_config", GamePropsPresets.defaultConfigJson());
                ActivityManager.getService().setAttestationConfig("gameprops_enabled", "1");
            }, true);
            return;
        }
        super.onEnableToggle(enabled);
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        action("gp_config_info", () -> {
            String raw = mConfig.getString("gameprops_config", "");
            if (raw.isEmpty()) return;
            String pretty = raw;
            try {
                pretty = new JSONObject(raw).toString(2);
            } catch (JSONException ignored) {
            }
            showJsonViewer(R.string.oa_gp_active_json, pretty);
        });
        action("gp_load_presets", () -> confirm(
                R.string.oa_gp_load_presets,
                R.string.oa_gp_load_presets_confirm,
                () -> work(() -> {
                    ActivityManager.getService().setAttestationConfig(
                            "gameprops_config", GamePropsPresets.defaultConfigJson());
                    ActivityManager.getService().setAttestationConfig("gameprops_enabled", "1");
                }, true)));
        action("gp_add_app", this::chooseApplication);
        action("gp_import", () -> pick("gameprops_config"));
        action("gp_edit", () -> edit("gameprops_config", R.string.oa_gp_edit,
                mConfig.getString("gameprops_config", ""), true));
        action("gp_delete", () -> confirm(R.string.oa_gp_delete, R.string.oa_gp_delete_confirm,
                () -> save("gameprops_config", "")));
    }

    private JSONObject configObject() {
        String raw = mConfig.getString("gameprops_config", "");
        if (!raw.isEmpty()) {
            try {
                JSONObject obj = new JSONObject(raw);
                if (!obj.has("games")) obj.put("games", new JSONObject());
                return obj;
            } catch (JSONException ignored) {
            }
        }
        JSONObject obj = new JSONObject();
        try {
            obj.put("enabled", true);
            obj.put("games", new JSONObject());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return obj;
    }

    private void chooseApplication() {
        if (getActivity() == null) return;
        PackageManager pm = getActivity().getPackageManager();
        List<ApplicationInfo> apps = new ArrayList<>();
        List<CharSequence> labels = new ArrayList<>();
        work(() -> {
            apps.addAll(pm.getInstalledApplications(0));
            apps.sort(Comparator.comparing(info -> info.loadLabel(pm).toString().toLowerCase()));
            for (ApplicationInfo info : apps) {
                labels.add(info.loadLabel(pm) + "\n" + info.packageName);
            }
        }, false, () -> {
            if (getActivity() == null || getActivity().isFinishing()) return;
            showDialog(new AlertDialog.Builder(getActivity())
                    .setTitle(R.string.oa_gp_add_app)
                    .setItems(labels.toArray(new CharSequence[0]), (dialog, which) ->
                            choosePreset(apps.get(which).packageName, false))
                    .setNegativeButton(android.R.string.cancel, null)
                    .create());
        });
    }

    private void choosePreset(String pkg, boolean allowRemove) {
        if (getActivity() == null) return;
        CharSequence[] base = GamePropsPresets.presetLabels();
        CharSequence[] items;
        if (allowRemove) {
            items = new CharSequence[base.length + 1];
            System.arraycopy(base, 0, items, 0, base.length);
            items[base.length] = getString(R.string.oa_gp_remove_app);
        } else {
            items = base;
        }
        showDialog(new AlertDialog.Builder(getActivity())
                .setTitle(pkg)
                .setItems(items, (dialog, index) -> {
                    if (allowRemove && index == base.length) {
                        removeApp(pkg);
                    } else {
                        setAppPreset(pkg, GamePropsPresets.PRESETS[index]);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create());
    }

    private void setAppPreset(String pkg, GamePropsPresets.Preset preset) {
        JSONObject root = configObject();
        try {
            root.put("enabled", true);
            JSONObject games = root.optJSONObject("games");
            if (games == null) {
                games = new JSONObject();
                root.put("games", games);
            }
            games.put(pkg, preset.toJson());
            String serialized = root.toString(2);
            work(() -> {
                ActivityManager.getService().setAttestationConfig("gameprops_config", serialized);
                ActivityManager.getService().setAttestationConfig("gameprops_enabled", "1");
            }, true);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private void removeApp(String pkg) {
        JSONObject root = configObject();
        JSONObject games = root.optJSONObject("games");
        if (games != null) {
            games.remove(pkg);
        }
        try {
            save("gameprops_config", root.toString(2));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    protected void updatePreferences() {
        String config = mConfig.getString("gameprops_config", "");
        boolean present = !config.isEmpty();
        findPreference("gameprops_enabled").setEnabled(true);
        findPreference("gp_delete").setEnabled(present);
        findPreference("gp_config_info").setSelectable(present);

        PreferenceCategory appList = findPreference("gp_app_list");
        appList.removeAll();
        int count = 0;
        if (present) {
            try {
                JSONObject root = new JSONObject(config);
                JSONObject games = root.optJSONObject("games");
                if (games != null) {
                    List<String> pkgs = new ArrayList<>();
                    Iterator<String> keys = games.keys();
                    while (keys.hasNext()) pkgs.add(keys.next());
                    Collections.sort(pkgs);
                    count = pkgs.size();
                    for (String pkg : pkgs) {
                        JSONObject props = games.optJSONObject(pkg);
                        Preference item = new Preference(getPrefContext());
                        item.setKey("gp_app:" + pkg);
                        item.setPersistent(false);
                        item.setIcon(R.drawable.ic_apps);
                        item.setTitle(pkg);
                        String presetName = GamePropsPresets.matchPresetName(props);
                        item.setSummary(presetName != null ? presetName
                                : getString(R.string.oa_gp_custom_props));
                        item.setOnPreferenceClickListener(preference -> {
                            choosePreset(pkg, true);
                            return true;
                        });
                        appList.addPreference(item);
                    }
                }
            } catch (JSONException ignored) {
            }
        }
        appList.setVisible(count > 0);
        if (present) {
            findPreference("gp_config_info").setSummary(
                    getString(R.string.oa_gp_config_count, count)
                            + "\n" + getString(R.string.oa_tap_view_json));
        } else {
            findPreference("gp_config_info").setSummary(getString(R.string.oa_attestation_empty));
        }
    }
}
