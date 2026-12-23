package dev.splitkeyboard;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String WIDTH = "key_width", HEIGHT = "key_height", BOTTOM = "bottom", SIDE = "side",
            OPACITY = "opacity", LIFT = "lift", AUTOCAP = "autocap", VIBRATION = "vibration", RECENT = "recent_emoji";

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int def(String key) {
        switch (key) {
            case WIDTH: return 70;
            case HEIGHT: return 86;
            case BOTTOM: return 3;
            case OPACITY: return 73;
            case VIBRATION: return 50;
            default: return 0;
        }
    }

    static int num(SharedPreferences p, String key) { return p.getInt(key, def(key)); }
}
