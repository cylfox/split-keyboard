package dev.splitkeyboard;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String WIDTH = "key_width", HEIGHT = "key_height", BOTTOM = "bottom", SIDE = "side",
            OPACITY = "opacity", LIFT = "lift", AUTOCAP = "autocap", VIBRATE = "vibrate", RECENT = "recent_emoji";

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int def(String key) {
        switch (key) {
            case WIDTH: case HEIGHT: return 100;
            case OPACITY: return 85;
            case BOTTOM: return 5;  // just above the gesture bar
            default: return 0;
        }
    }

    static int num(SharedPreferences p, String key) { return p.getInt(key, def(key)); }
}
