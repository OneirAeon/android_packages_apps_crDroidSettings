/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.IPackageDataObserver;
import android.graphics.drawable.Drawable;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.crdroid.settings.ui.ExpressivePalette;
import com.crdroid.settings.ui.ExpressivePreferenceFragment;

import org.json.JSONException;
import org.json.JSONObject;

public class PlayIntegritySettings extends AttestationSettings {
    private static final String STATE_ADVANCED_EXPANDED = "pif_advanced_expanded";
    private static final String[] FLAGS = {"spoofBuild", "spoofProps", "spoofProvider",
            "spoofSignature", "spoofVendingBuild", "spoofVendingSdk"};
    private static final boolean[] DEFAULTS = {true, true, false, false, true, false};
    private boolean mAdvancedExpanded;

    @Override protected int xmlResource() { return R.xml.oa_pif_settings; }
    @Override protected String enableKey() { return "pif_enabled"; }

    @Override
    protected String transformInput(String kind, String value) {
        if ("pif_config".equals(kind)) {
            return PifFetcher.INSTANCE.normalizeImportedPif(value);
        }
        return value;
    }

    @Override
    protected void onEnableToggle(boolean enabled) {
        if (enabled && mConfig.getString("pif_config", "").isEmpty()) {
            fetchFromServer();
            return;
        }
        super.onEnableToggle(enabled);
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            mAdvancedExpanded = state.getBoolean(STATE_ADVANCED_EXPANDED, false);
        }
        action("pif_advanced_toggle", () -> {
            mAdvancedExpanded = !mAdvancedExpanded;
            updateAdvancedDropdown(profile(), !mConfig.getString("pif_config", "").isEmpty());
            if (getListView() != null) {
                getListView().invalidateItemDecorations();
            }
        });
        action("pif_profile", () -> {
            String raw = mConfig.getString("pif_config", "");
            if (raw.isEmpty()) return;
            String pretty = raw;
            try {
                pretty = new JSONObject(raw).toString(2);
            } catch (JSONException ignored) {
            }
            showJsonViewer(R.string.oa_pif_active_json, pretty);
        });
        action("pif_fetch", this::showChannelPicker);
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

    @Override
    public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_ADVANCED_EXPANDED, mAdvancedExpanded);
    }

    private void fetchFromServer() {
        if (getActivity() == null) return;
        final Context appContext = getActivity().getApplicationContext();
        workWithErrorDetail(() -> PifAutoRefresh.INSTANCE.fetchNow(appContext), true);
    }

    private void showChannelPicker() {
        if (getActivity() == null) return;
        final PifFetcher.PifChannel[] channels = {
                PifFetcher.PifChannel.LATEST_RELEASE,
                PifFetcher.PifChannel.CANARY,
                PifFetcher.PifChannel.COMMUNITY_GITHUB
        };
        final CharSequence[] labels = {
                getString(R.string.oa_pif_channel_beta),
                getString(R.string.oa_pif_channel_canary),
                getString(R.string.oa_pif_channel_community)
        };
        showDialog(new AlertDialog.Builder(getActivity())
                .setTitle(R.string.oa_pif_select_channel)
                .setItems(labels, (dialog, which) -> showDevicePicker(channels[which]))
                .setNegativeButton(android.R.string.cancel, null)
                .create());
    }

    private void showDevicePicker(PifFetcher.PifChannel channel) {
        if (getActivity() == null) return;
        final List<String> codes = new ArrayList<>();
        final List<CharSequence> labels = new ArrayList<>();
        codes.add(null);
        labels.add(getString(R.string.oa_pif_device_auto));
        for (Map.Entry<String, String> entry : PifFetcher.INSTANCE.getDEVICE_MODEL_MAP().entrySet()) {
            codes.add(entry.getKey());
            labels.add(entry.getValue() + " (" + entry.getKey() + ")");
        }
        final CharSequence[] items = labels.toArray(new CharSequence[0]);
        showDialog(new AlertDialog.Builder(getActivity())
                .setTitle(R.string.oa_pif_select_device)
                .setItems(items, (dialog, which) -> fetchSelectedDevice(channel, codes.get(which)))
                .setNegativeButton(android.R.string.cancel, null)
                .create());
    }

    private void fetchSelectedDevice(PifFetcher.PifChannel channel, String deviceCode) {
        if (getActivity() == null) return;
        final Context appContext = getActivity().getApplicationContext();
        workWithErrorDetail(
                () -> PifAutoRefresh.INSTANCE.fetchDevice(appContext, channel, deviceCode), true);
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
        findPreference("pif_enabled").setEnabled(true);
        ((SwitchPreferenceCompat) findPreference("pif_auto_refresh")).setChecked(
                PifAutoRefresh.INSTANCE.isEnabled(getActivity()));
        findPreference("pif_delete").setEnabled(present);
        findPreference("pif_reset").setEnabled(present);
        findPreference("pif_profile").setSelectable(present);
        JSONObject profile = profile();
        StringBuilder summary = new StringBuilder();
        String model = profile.optString("MODEL", "");
        String patch = profile.optString("SECURITY_PATCH", "");
        String fingerprint = profile.optString("FINGERPRINT", "");
        if (!model.isEmpty()) summary.append(model);
        if (!patch.isEmpty()) {
            if (summary.length() > 0) summary.append(" \u00b7 ");
            summary.append(patch);
        }
        if (!fingerprint.isEmpty()) {
            if (summary.length() > 0) summary.append('\n');
            summary.append(fingerprint);
        }
        if (present) {
            if (summary.length() > 0) summary.append('\n');
            summary.append(getString(R.string.oa_tap_view_json));
        }
        findPreference("pif_profile").setSummary(summary.length() == 0
                ? getString(present ? R.string.oa_pif_profile_present : R.string.oa_attestation_empty)
                : summary.toString());
        updateAdvancedDropdown(profile, present);
    }

    private void updateAdvancedDropdown(JSONObject profile, boolean present) {
        int activeCount = 0;
        for (int i = 0; i < FLAGS.length; i++) {
            SwitchPreferenceCompat toggle = findPreference(FLAGS[i]);
            String value = profile.optString(FLAGS[i], Boolean.toString(DEFAULTS[i]));
            boolean checked = value.equals("1") || value.equalsIgnoreCase("true");
            if (checked) activeCount++;
            toggle.setChecked(checked);
            toggle.setEnabled(present);
            toggle.setVisible(mAdvancedExpanded);
        }
        Preference reset = findPreference("pif_reset");
        if (reset != null) {
            reset.setEnabled(present);
            reset.setVisible(mAdvancedExpanded);
        }
        Preference toggleHeader = findPreference("pif_advanced_toggle");
        if (toggleHeader != null && getContext() != null) {
            toggleHeader.setSummary(getString(
                    R.string.oa_pif_advanced_summary, activeCount, FLAGS.length));
            int iconRes = mAdvancedExpanded
                    ? R.drawable.ic_settings_expand_less
                    : R.drawable.ic_settings_expand_more;
            Drawable rawIcon = getContext().getDrawable(iconRes);
            if (rawIcon != null) {
                toggleHeader.setIcon(new ExpressivePreferenceFragment.TonalIconBadgeDrawable(
                        getContext(),
                        rawIcon,
                        ExpressivePalette.badgeContainer(
                                getContext(), ExpressivePalette.BadgeTone.INDIGO),
                        ExpressivePalette.badgeContent(
                                getContext(), ExpressivePalette.BadgeTone.INDIGO)));
            }
        }
    }
}
