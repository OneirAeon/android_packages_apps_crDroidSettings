/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** Built-in device spoofing presets ported from crDroid / Evolution-X PixelPropsUtils. */
final class GamePropsPresets {

    static final class Preset {
        final String name;
        final Map<String, String> fields;

        Preset(String name, String... kvPairs) {
            this.name = name;
            this.fields = new LinkedHashMap<>();
            for (int i = 0; i + 1 < kvPairs.length; i += 2) {
                this.fields.put(kvPairs[i], kvPairs[i + 1]);
            }
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            for (Map.Entry<String, String> entry : fields.entrySet()) {
                obj.put(entry.getKey(), entry.getValue());
            }
            return obj;
        }
    }

    static final Preset[] PRESETS = new Preset[]{
            new Preset("ASUS ROG Phone 6",
                    "BRAND", "asus",
                    "MANUFACTURER", "asus",
                    "DEVICE", "AI2201",
                    "MODEL", "ASUS_AI2201"),
            new Preset("Samsung Galaxy S24 Ultra",
                    "BRAND", "SAMSUNG",
                    "DEVICE", "S24 ULTRA",
                    "MANUFACTURER", "SM-S928B",
                    "MODEL", "SM-S928B"),
            new Preset("Lenovo Legion Y700",
                    "MANUFACTURER", "lenovo",
                    "MODEL", "Lenovo TB-9707F"),
            new Preset("OnePlus 8 Pro",
                    "MANUFACTURER", "OnePlus",
                    "MODEL", "IN2020"),
            new Preset("OnePlus 9 Pro",
                    "MANUFACTURER", "OnePlus",
                    "MODEL", "LE2123"),
            new Preset("Xiaomi 11T Pro",
                    "MANUFACTURER", "Xiaomi",
                    "MODEL", "2107113SI"),
            new Preset("Xiaomi 13 Pro",
                    "BRAND", "Xiaomi",
                    "MANUFACTURER", "Xiaomi",
                    "MODEL", "2210132C"),
            new Preset("POCO F5",
                    "MANUFACTURER", "Xiaomi",
                    "MODEL", "23049PCD8G"),
            new Preset("Black Shark 4",
                    "MANUFACTURER", "blackshark",
                    "MODEL", "2SM-X706B"),
    };

    private static final String[][] DEFAULT_GAME_PACKAGES = new String[][]{
            // ASUS ROG Phone 6 (0)
            {"com.ea.gp.fifamobile", "com.gameloft.android.ANMP.GloftA9HM",
                    "com.madfingergames.legends", "com.pearlabyss.blackdesertm",
                    "com.pearlabyss.blackdesertm.gl"},
            // Samsung Galaxy S24 Ultra (1)
            {"com.pubg.imobile", "com.pubg.krmobile", "com.rekoo.pubgm",
                    "com.tencent.ig", "com.tencent.tmgp.pubgmhd", "com.vng.pubgmobile"},
            // Lenovo Legion Y700 (2)
            {"com.activision.callofduty.shooter", "com.garena.game.codm",
                    "com.tencent.tmgp.kr.codm", "com.vng.codmvn"},
            // OnePlus 8 Pro (3)
            {"com.netease.lztgglobal", "com.riotgames.league.wildrift",
                    "com.riotgames.league.wildrifttw", "com.riotgames.league.wildriftvn",
                    "com.riotgames.league.teamfighttactics",
                    "com.riotgames.league.teamfighttacticstw",
                    "com.riotgames.league.teamfighttacticsvn"},
            // OnePlus 9 Pro (4)
            {"com.epicgames.fortnite", "com.epicgames.portal", "com.tencent.lolm"},
            // Xiaomi 11T Pro (5)
            {"com.ea.gp.apexlegendsmobilefps", "com.levelinfinite.hotta.gp",
                    "com.supercell.clashofclans", "com.vng.mlbbvn"},
            // Xiaomi 13 Pro (6)
            {"com.levelinfinite.sgameGlobal", "com.tencent.tmgp.sgame"},
            // POCO F5 (7)
            {"com.dts.freefiremax", "com.dts.freefireth", "com.mobile.legends"},
            // Black Shark 4 (8)
            {"com.proximabeta.mf.uamo"},
    };

    private GamePropsPresets() {}

    static CharSequence[] presetLabels() {
        CharSequence[] labels = new CharSequence[PRESETS.length];
        for (int i = 0; i < PRESETS.length; i++) {
            String model = PRESETS[i].fields.get("MODEL");
            labels[i] = PRESETS[i].name + (model != null ? " (" + model + ")" : "");
        }
        return labels;
    }

    static String matchPresetName(JSONObject props) {
        if (props == null) return null;
        String model = props.optString("MODEL", "");
        for (Preset preset : PRESETS) {
            if (model.equals(preset.fields.get("MODEL"))) {
                return preset.name;
            }
        }
        return model.isEmpty() ? null : model;
    }

    static JSONObject defaultConfigObject() {
        JSONObject root = new JSONObject();
        JSONObject games = new JSONObject();
        try {
            root.put("enabled", true);
            for (int i = 0; i < PRESETS.length && i < DEFAULT_GAME_PACKAGES.length; i++) {
                for (String pkg : DEFAULT_GAME_PACKAGES[i]) {
                    games.put(pkg, PRESETS[i].toJson());
                }
            }
            root.put("games", games);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return root;
    }

    static String defaultConfigJson() {
        try {
            return defaultConfigObject().toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
