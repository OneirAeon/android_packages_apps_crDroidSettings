/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import android.os.Bundle;

import com.android.settings.R;

public class GamePropsSettings extends AttestationSettings {
    @Override protected int xmlResource() { return R.xml.oa_gameprops_settings; }
    @Override protected String enableKey() { return "gameprops_enabled"; }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        action("gp_import", () -> pick("gameprops_config"));
        action("gp_edit", () -> edit("gameprops_config", R.string.oa_gp_edit,
                mConfig.getString("gameprops_config", ""), true));
        action("gp_delete", () -> confirm(R.string.oa_gp_delete, R.string.oa_gp_delete_confirm,
                () -> save("gameprops_config", "")));
    }

    @Override
    protected void updatePreferences() {
        String config = mConfig.getString("gameprops_config", "");
        boolean present = !config.isEmpty();
        findPreference("gameprops_enabled").setEnabled(present);
        findPreference("gp_delete").setEnabled(present);
        findPreference("gp_config_info").setSummary(present
                ? getString(R.string.oa_gp_config_present) : getString(R.string.oa_attestation_empty));
    }
}