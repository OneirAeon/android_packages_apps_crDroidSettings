/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.settings.R;
import com.crdroid.settings.ui.ExpressivePalette;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    private static final class PickerAppItem {
        final String packageName;
        final String label;
        final boolean isSystem;

        PickerAppItem(String packageName, String label, boolean isSystem) {
            this.packageName = packageName;
            this.label = label;
            this.isSystem = isSystem;
        }
    }

    private void chooseApplication() {
        if (getActivity() == null) return;
        final Context ctx = getActivity();
        final PackageManager pm = ctx.getPackageManager();
        final List<PickerAppItem> allApps = new ArrayList<>();
        work(() -> {
            for (ApplicationInfo info : pm.getInstalledApplications(0)) {
                if (info.packageName == null || !info.packageName.contains(".")) continue;
                CharSequence rawLabel = info.loadLabel(pm);
                String label = rawLabel != null ? rawLabel.toString().trim() : info.packageName;
                if (label.isEmpty()) label = info.packageName;
                boolean isSystem = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                allApps.add(new PickerAppItem(info.packageName, label, isSystem));
            }
            allApps.sort(Comparator.comparing(a -> a.label.toLowerCase(Locale.ROOT)));
        }, false, () -> {
            if (getActivity() == null || getActivity().isFinishing()) return;
            showAppPickerDialog(ctx, pm, allApps);
        });
    }

    private void showAppPickerDialog(Context ctx, PackageManager pm, List<PickerAppItem> allApps) {
        final float density = ctx.getResources().getDisplayMetrics().density;
        final int pad16 = Math.round(16f * density);
        final int pad12 = Math.round(12f * density);
        final int pad10 = Math.round(10f * density);
        final int pad8 = Math.round(8f * density);
        final int onSurface = ExpressivePalette.onSurface(ctx);
        final int onSurfaceVar = ExpressivePalette.onSurfaceVariant(ctx);
        final int cardBg = ExpressivePalette.cardSurface(ctx);
        final int searchBg = ExpressivePalette.cardSurfaceHigh(ctx);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad16, pad8, pad16, 0);

        EditText searchInput = new EditText(ctx);
        searchInput.setHint(R.string.oa_ts_search_hint);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        searchInput.setTextColor(onSurface);
        searchInput.setHintTextColor(onSurfaceVar);
        searchInput.setPadding(pad16, pad10, pad16, pad10);
        GradientDrawable searchShape = new GradientDrawable();
        searchShape.setShape(GradientDrawable.RECTANGLE);
        searchShape.setColor(searchBg);
        searchShape.setCornerRadius(24f * density);
        searchInput.setBackground(searchShape);
        container.addView(searchInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        CheckBox showSystemCheck = new CheckBox(ctx);
        showSystemCheck.setText(R.string.oa_ts_show_system);
        showSystemCheck.setChecked(false);
        showSystemCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        showSystemCheck.setTextColor(onSurfaceVar);
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        checkLp.topMargin = pad8;
        checkLp.bottomMargin = Math.round(6f * density);
        container.addView(showSystemCheck, checkLp);

        TextView emptyView = new TextView(ctx);
        emptyView.setText(R.string.oa_ts_no_apps_found);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        emptyView.setTextColor(onSurfaceVar);
        emptyView.setPadding(0, Math.round(28f * density), 0, Math.round(28f * density));
        emptyView.setVisibility(View.GONE);
        container.addView(emptyView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        RecyclerView recyclerView = new RecyclerView(ctx);
        recyclerView.setLayoutManager(new LinearLayoutManager(ctx));
        container.addView(recyclerView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(380f * density)));

        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(R.string.oa_gp_add_app)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        final List<PickerAppItem> filtered = new ArrayList<>();
        final Map<String, Drawable> iconCache = new HashMap<>();
        final int iconSize = Math.round(38f * density);
        final float rowRadius = 14f * density;
        final int rowGap = Math.round(3f * density);
        final int rippleColor = ExpressivePalette.rippleColor(ctx);

        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter =
                new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    @NonNull
                    @Override
                    public RecyclerView.ViewHolder onCreateViewHolder(
                            @NonNull ViewGroup parent, int viewType) {
                        LinearLayout row = new LinearLayout(ctx);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setMinimumHeight(Math.round(56f * density));
                        row.setPadding(pad12, pad8, pad12, pad8);
                        RecyclerView.LayoutParams rowLp = new RecyclerView.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                        rowLp.bottomMargin = rowGap;
                        row.setLayoutParams(rowLp);

                        GradientDrawable bg = new GradientDrawable();
                        bg.setShape(GradientDrawable.RECTANGLE);
                        bg.setColor(cardBg);
                        bg.setCornerRadius(rowRadius);
                        GradientDrawable mask = new GradientDrawable();
                        mask.setShape(GradientDrawable.RECTANGLE);
                        mask.setColor(Color.WHITE);
                        mask.setCornerRadius(rowRadius);
                        row.setBackground(new RippleDrawable(
                                ColorStateList.valueOf(rippleColor), bg, mask));

                        ImageView iconView = new ImageView(ctx);
                        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        LinearLayout.LayoutParams iconLp =
                                new LinearLayout.LayoutParams(iconSize, iconSize);
                        iconLp.setMarginEnd(pad12);
                        row.addView(iconView, iconLp);

                        LinearLayout textCol = new LinearLayout(ctx);
                        textCol.setOrientation(LinearLayout.VERTICAL);
                        row.addView(textCol, new LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                        TextView nameView = new TextView(ctx);
                        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                        nameView.setTextColor(onSurface);
                        nameView.setSingleLine(true);
                        nameView.setEllipsize(TextUtils.TruncateAt.END);
                        textCol.addView(nameView);

                        TextView pkgView = new TextView(ctx);
                        pkgView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                        pkgView.setTextColor(onSurfaceVar);
                        pkgView.setSingleLine(true);
                        pkgView.setEllipsize(TextUtils.TruncateAt.END);
                        textCol.addView(pkgView);

                        row.setTag(new View[]{iconView, nameView, pkgView});
                        return new RecyclerView.ViewHolder(row) {};
                    }

                    @Override
                    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int pos) {
                        PickerAppItem item = filtered.get(pos);
                        View[] views = (View[]) holder.itemView.getTag();
                        ImageView iconView = (ImageView) views[0];
                        TextView nameView = (TextView) views[1];
                        TextView pkgView = (TextView) views[2];

                        nameView.setText(item.label);
                        pkgView.setText(item.packageName);
                        Drawable icon = iconCache.get(item.packageName);
                        if (icon == null) {
                            try {
                                icon = pm.getApplicationIcon(item.packageName);
                            } catch (PackageManager.NameNotFoundException e) {
                                icon = pm.getDefaultActivityIcon();
                            }
                            iconCache.put(item.packageName, icon);
                        }
                        iconView.setImageDrawable(icon);
                        holder.itemView.setOnClickListener(v -> {
                            dialog.dismiss();
                            choosePreset(item.packageName, false);
                        });
                    }

                    @Override
                    public int getItemCount() {
                        return filtered.size();
                    }
                };
        recyclerView.setAdapter(adapter);

        Runnable applyFilter = () -> {
            String query = searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
            boolean includeSystem = showSystemCheck.isChecked();
            filtered.clear();
            for (PickerAppItem item : allApps) {
                if (!includeSystem && item.isSystem) continue;
                if (!query.isEmpty()
                        && !item.label.toLowerCase(Locale.ROOT).contains(query)
                        && !item.packageName.toLowerCase(Locale.ROOT).contains(query)) {
                    continue;
                }
                filtered.add(item);
            }
            adapter.notifyDataSetChanged();
            boolean isEmpty = filtered.isEmpty();
            emptyView.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            recyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        };

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { applyFilter.run(); }
        });
        showSystemCheck.setOnCheckedChangeListener((btn, checked) -> applyFilter.run());
        applyFilter.run();

        showDialog(dialog);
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
                    PackageManager pm = getActivity() != null
                            ? getActivity().getPackageManager() : null;
                    for (String pkg : pkgs) {
                        JSONObject props = games.optJSONObject(pkg);
                        Preference item = new Preference(getPrefContext());
                        item.setKey("gp_app:" + pkg);
                        item.setPersistent(false);
                        item.setIcon(R.drawable.ic_apps);
                        String title = pkg;
                        if (pm != null) {
                            try {
                                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                                CharSequence lbl = ai.loadLabel(pm);
                                if (lbl != null && lbl.length() > 0) {
                                    title = lbl.toString();
                                }
                            } catch (PackageManager.NameNotFoundException ignored) {
                            }
                        }
                        item.setTitle(title);
                        String presetName = GamePropsPresets.matchPresetName(props);
                        String presetLabel = presetName != null ? presetName
                                : getString(R.string.oa_gp_custom_props);
                        item.setSummary(title.equals(pkg)
                                ? presetLabel
                                : presetLabel + " · " + pkg);
                        item.setOnPreferenceClickListener(preference -> {
                            choosePreset(pkg, true);
                            return true;
                        });
                        appList.addPreference(item);
                    }
                    applyExpressiveIconBadges();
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
