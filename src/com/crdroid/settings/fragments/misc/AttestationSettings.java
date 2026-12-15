/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.crdroid.settings.ui.ExpressivePreferenceFragment;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Common manual configuration UI; never saves private input in fragment state. */
public abstract class AttestationSettings extends ExpressivePreferenceFragment {
    private static final int IMPORT = 41;
    private static final int EXPORT_TARGETS = 42;
    private final ExecutorService mWorker = Executors.newSingleThreadExecutor();
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private boolean mBusy;
    private boolean mDestroyed;
    private String mImportKind;
    private final java.util.List<AlertDialog> mDialogs = new java.util.ArrayList<>();
    protected Bundle mConfig = new Bundle();

    protected abstract int xmlResource();
    protected abstract String enableKey();
    protected abstract void updatePreferences();

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) mImportKind = state.getString("import_kind");
        addPreferencesFromResource(xmlResource());
        getPreferenceScreen().setEnabled(false);
        SwitchPreferenceCompat enabled = findPreference(enableKey());
        enabled.setOnPreferenceChangeListener((preference, value) -> {
            onEnableToggle(Boolean.TRUE.equals(value));
            return false;
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("import_kind", mImportKind);
    }

    @Override
    public void onDestroy() {
        mDestroyed = true;
        for (AlertDialog dialog : new java.util.ArrayList<>(mDialogs)) dialog.dismiss();
        mWorker.shutdown();
        super.onDestroy();
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    protected String transformInput(String kind, String value) {
        return value;
    }

    protected void onEnableToggle(boolean enabled) {
        save(enableKey(), enabled ? "1" : "0");
    }

    protected void showJsonViewer(int title, String json) {
        if (getActivity() == null) return;
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(16f * density);
        ScrollView scroll = new ScrollView(getActivity());
        TextView view = new TextView(getActivity());
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextSize(12f);
        view.setTextIsSelectable(true);
        view.setPadding(pad, pad, pad, pad);
        view.setText(json);
        scroll.addView(view);
        showDialog(new AlertDialog.Builder(getActivity())
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, null)
                .create());
    }

    protected void action(String key, Runnable action) {
        findPreference(key).setOnPreferenceClickListener(preference -> {
            action.run();
            return true;
        });
    }

    protected void showDialog(AlertDialog dialog) {
        if (mDestroyed || !isAdded()) return;
        mDialogs.add(dialog);
        dialog.setOnDismissListener(ignored -> mDialogs.remove(dialog));
        dialog.show();
    }

    protected void confirm(int title, int message, Runnable accepted) {
        showDialog(new AlertDialog.Builder(getActivity()).setTitle(title).setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> accepted.run()).create());
    }

    protected void edit(String kind, int title, String current, boolean multiline) {
        EditText input = new EditText(getActivity());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(
                multiline ? AttestationFile.PROFILE_LIMIT : 128)});
        input.setText(current);
        input.setSaveEnabled(false);
        AlertDialog editor = new AlertDialog.Builder(getActivity()).setTitle(title)
                .setMessage(R.string.oa_attestation_restart_notice).setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null).create();
        editor.setOnShowListener(ignored -> editor.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String value = input.getText().toString();
                    Runnable saveInput = () -> {
                        if (mBusy || mDestroyed) return;
                        input.setEnabled(false);
                        editor.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                        work(() -> ActivityManager.getService().setAttestationConfig(
                                        kind, transformInput(kind, value)),
                                true, () -> {
                                    input.setText("");
                                    editor.dismiss();
                                }, () -> {
                                    input.setEnabled(true);
                                    editor.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                });
                    };
                    if (value.trim().isEmpty() && !kind.equals("ts_patch")) {
                        confirm(R.string.oa_attestation_clear,
                                R.string.oa_attestation_clear_confirm, saveInput);
                    } else saveInput.run();
                }));
        showDialog(editor);
    }

    protected void pick(String kind) {
        mImportKind = kind;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                .addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(intent, IMPORT);
        } catch (RuntimeException e) {
            mImportKind = null;
            showError();
        }
    }

    protected void exportTargets() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, "trickystore-targets.txt");
        try {
            startActivityForResult(intent, EXPORT_TARGETS);
        } catch (RuntimeException e) {
            showError();
        }
    }

    @Override
    public void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != IMPORT && request != EXPORT_TARGETS) return;
        final String kind = mImportKind;
        mImportKind = null;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final Context context = getActivity().getApplicationContext();
        if (request == EXPORT_TARGETS) {
            work(() -> {
                String targets = ActivityManager.getService().getAttestationConfig()
                        .getString("ts_targets", "");
                try (OutputStream output = context.getContentResolver()
                        .openOutputStream(uri, "wt")) {
                    if (output == null) throw new java.io.IOException("No output stream");
                    output.write(targets.getBytes(StandardCharsets.UTF_8));
                }
            }, true);
        } else if (kind != null) {
            final int limit = kind.equals("ts_keybox")
                    ? AttestationFile.KEYBOX_LIMIT : AttestationFile.PROFILE_LIMIT;
            work(() -> {
                String value;
                try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                    value = AttestationFile.read(input, limit);
                }
                if (value.trim().isEmpty()) throw new IllegalArgumentException("Empty import");
                ActivityManager.getService().setAttestationConfig(
                        kind, transformInput(kind, value));
            }, true);
        }
    }

    protected void save(String kind, String value) {
        work(() -> ActivityManager.getService().setAttestationConfig(kind, value), true);
    }

    protected interface Operation {
        void run() throws Exception;
    }

    protected void work(Operation operation, boolean notify) {
        work(operation, notify, () -> {});
    }

    protected void work(Operation operation, boolean notify, Runnable completed) {
        work(operation, notify, completed, () -> {}, false);
    }

    protected void workWithErrorDetail(Operation operation, boolean notify) {
        work(operation, notify, () -> {}, () -> {}, true);
    }

    private void work(Operation operation, boolean notify, Runnable completed, Runnable rejected) {
        work(operation, notify, completed, rejected, false);
    }

    private void work(Operation operation, boolean notify, Runnable completed, Runnable rejected,
            boolean showErrorDetail) {
        if (mBusy || mDestroyed) return;
        mBusy = true;
        getPreferenceScreen().setEnabled(false);
        mWorker.execute(() -> {
            Bundle loaded = null;
            boolean failed = false;
            String errorDetail = null;
            try {
                operation.run();
                loaded = ActivityManager.getService().getAttestationConfig();
            } catch (Exception e) {
                // Never put imported XML, private keys or exception payloads in UI/logs
                // unless explicitly opted in for non-secret operations like PIF fetch.
                failed = true;
                if (showErrorDetail) {
                    errorDetail = e.getMessage();
                }
            }
            final Bundle config = loaded;
            final boolean error = failed;
            final String detail = errorDetail;
            mMain.post(() -> {
                if (mDestroyed || !isAdded()) return;
                mBusy = false;
                getPreferenceScreen().setEnabled(config != null);
                if (config != null) {
                    mConfig = config;
                    ((SwitchPreferenceCompat) findPreference(enableKey()))
                            .setChecked(config.getBoolean(enableKey(), false));
                    updatePreferences();
                    applyExpressiveIconBadges();
                }
                if (error) {
                    rejected.run();
                    showError(detail);
                    // A rejected import must leave the existing configuration usable.
                    if (notify) refresh();
                } else {
                    if (notify) Toast.makeText(getActivity(), R.string.oa_attestation_saved,
                            Toast.LENGTH_SHORT).show();
                    completed.run();
                }
            });
        });
    }

    private void refresh() {
        work(() -> {}, false);
    }

    private void showError() {
        showError(null);
    }

    private void showError(String detail) {
        if (!isAdded()) return;
        if (detail != null && !detail.trim().isEmpty()) {
            Toast.makeText(getActivity(), detail, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(getActivity(), R.string.oa_attestation_error,
                    Toast.LENGTH_LONG).show();
        }
    }
}
