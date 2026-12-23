package dev.splitkeyboard;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inspector.WindowInspector;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    private static final int[] SLIDERS = {R.id.key_width, R.id.key_height, R.id.bottom, R.id.side, R.id.opacity};
    private static final String[] SLIDER_KEYS = {Prefs.WIDTH, Prefs.HEIGHT, Prefs.BOTTOM, Prefs.SIDE, Prefs.OPACITY};
    private static final int[][] TIPS = {{R.string.tip_space, R.string.tip_space_does},
            {R.string.tip_hold, R.string.tip_hold_does}, {R.string.tip_shift, R.string.tip_shift_does},
            {R.string.tip_emoji, R.string.tip_emoji_does}, {R.string.tip_symbols, R.string.tip_symbols_does}};
    private static final long CHECK_EVERY = 200;

    private final SeekBar[] seeks = new SeekBar[SLIDERS.length];
    private SharedPreferences prefs;
    private InputMethodManager imm;
    private View root, content;
    private ScrollView scroll;
    private Haptics haptics;
    private SeekBar vibration;
    private long lastPulse;
    private EditText field;
    private boolean ready, tuning, dragging;
    private int closedScroll;
    private View lastUsed;

    // Neither the keyboard opening without insets nor the picker saving its choice calls back here.
    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (!ready) updateSetup();
            followKeyboard();
            root.postDelayed(this, CHECK_EVERY);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Prefs.get(this);
        imm = getSystemService(InputMethodManager.class);
        setContentView(R.layout.settings);
        root = findViewById(R.id.root);
        scroll = findViewById(R.id.scroll);
        content = findViewById(R.id.content);
        field = findViewById(R.id.field);
        pad();
        scroll.addOnLayoutChangeListener((v, l, t, r, b, l0, t0, r0, b0) -> {
            if (tuning && b != b0) scroll.post(this::reveal);
        });

        step(R.id.step_enable, "1", R.string.enable, R.string.turn_on,
                v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        step(R.id.step_choose, "2", R.string.choose, R.string.pick, v -> imm.showInputMethodPicker());
        findViewById(R.id.open).setOnClickListener(v -> {
            field.requestFocus();
            imm.showSoftInput(field, 0);
        });
        findViewById(R.id.done).setOnClickListener(v -> imm.hideSoftInputFromWindow(root.getWindowToken(), 0));

        seeks[0] = slider(SLIDERS[0], SLIDER_KEYS[0], R.string.key_width, 50, 125);
        seeks[1] = slider(SLIDERS[1], SLIDER_KEYS[1], R.string.key_height, 70, 130);
        seeks[2] = slider(SLIDERS[2], SLIDER_KEYS[2], R.string.bottom, 0, 40);
        seeks[3] = slider(SLIDERS[3], SLIDER_KEYS[3], R.string.side, 0, 15);
        seeks[4] = slider(SLIDERS[4], SLIDER_KEYS[4], R.string.opacity, 30, 100);
        findViewById(R.id.reset).setOnClickListener(v -> reset());
        haptics = new Haptics(this, Prefs.num(prefs, Prefs.VIBRATION));
        vibration = slider(R.id.vibration, Prefs.VIBRATION, R.string.vibration, 0, 100);
        orderFocus();

        toggle(R.id.lift, Prefs.LIFT);
        toggle(R.id.autocap, Prefs.AUTOCAP);
        ViewGroup tips = findViewById(R.id.tip_grid);
        for (int[] t : TIPS) {
            View tip = getLayoutInflater().inflate(R.layout.tip, tips, false);
            ((TextView) tip.findViewById(R.id.label)).setText(t[0]);
            ((TextView) tip.findViewById(R.id.value)).setText(t[1]);
            tips.addView(tip);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        updateSetup();
        root.removeCallbacks(check);
        root.post(check);
    }

    @Override protected void onPause() {
        root.removeCallbacks(check);
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) updateSetup();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void pad() {
        int side = tuning ? dp(4) : dp(Math.max(16, (getResources().getConfiguration().screenWidthDp - 760) / 2f));
        content.setPadding(side, tuning ? 0 : dp(8), side, tuning ? 0 : dp(12));
    }

    // ---- setup ----

    private void step(int id, String number, int label, int action, View.OnClickListener run) {
        View row = findViewById(id);
        row.<TextView>findViewById(R.id.badge).setTag(number);
        row.<TextView>findViewById(R.id.label).setText(label);
        TextView go = row.findViewById(R.id.go);
        go.setText(action);
        go.setOnClickListener(run);
    }

    private void showStep(int id, boolean done, boolean available) {
        View row = findViewById(id);
        TextView badge = row.findViewById(R.id.badge);
        badge.setText(done ? "\u2713" : (String) badge.getTag());
        badge.setActivated(done);
        TextView state = row.findViewById(R.id.state);
        String text = getString(done ? R.string.finished : available ? R.string.todo : R.string.after_first);
        if (!text.contentEquals(state.getText())) state.setText(text);
        row.findViewById(R.id.go).setVisibility(done || !available ? View.GONE : View.VISIBLE);
    }

    private void updateSetup() {
        boolean enabled = false;
        for (InputMethodInfo i : imm.getEnabledInputMethodList()) enabled |= i.getPackageName().equals(getPackageName());
        String current = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean chosen = enabled && current != null && current.startsWith(getPackageName() + "/");
        showStep(R.id.step_enable, enabled, true);
        showStep(R.id.step_choose, chosen, enabled);
        boolean moveFocus = chosen && findViewById(R.id.setup).hasFocus();
        ready = chosen;
        showParts();
        if (moveFocus) findViewById(R.id.open).requestFocus();
    }

    private void show(int id, boolean on) { findViewById(id).setVisibility(on ? View.VISIBLE : View.GONE); }

    private void showParts() {
        show(R.id.backdrop, tuning);
        show(R.id.header, !tuning);
        show(R.id.open, ready);
        show(R.id.setup, !tuning && !ready);
        show(R.id.look_title, !tuning);
        show(R.id.try_row, ready || tuning);
        show(R.id.done, tuning);
        show(R.id.typing, !tuning);
        show(R.id.tips, !tuning);
    }

    // ---- tuning ----

    private static KeyboardView findKeyboard(View v) {
        if (v instanceof KeyboardView) return (KeyboardView) v;
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            KeyboardView k = findKeyboard(g.getChildAt(i));
            if (k != null) return k;
        }
        return null;
    }

    private static KeyboardView openKeyboard() {
        for (View v : WindowInspector.getGlobalWindowViews()) {
            KeyboardView k = findKeyboard(v);
            if (k != null && k.isShown() && k.getHeight() > 0) return k;
        }
        return null;
    }

    // While the keyboard is open the sliders live in the strip above its keys, the only area no setting can cover.
    private void followKeyboard() {
        KeyboardView keyboard = openKeyboard();
        if ((keyboard != null) != tuning) setTuning(keyboard != null);
        if (dragging) return;
        int height = ViewGroup.LayoutParams.MATCH_PARENT;
        if (tuning) {
            int[] keys = new int[2], at = new int[2];
            keyboard.getLocationOnScreen(keys);
            root.getLocationOnScreen(at);
            height = Math.max(dp(56), Math.min(root.getHeight(), keys[1] + keyboard.keysTop() - at[1]));
        }
        ViewGroup.LayoutParams p = scroll.getLayoutParams();
        if (p.height == height) return;
        p.height = height;
        scroll.setLayoutParams(p);
    }

    private void reveal() {
        if (lastUsed == null) scroll.scrollTo(0, 0);
        else lastUsed.requestRectangleOnScreen(new Rect(0, 0, lastUsed.getWidth(), lastUsed.getHeight()), true);
    }

    private void setTuning(boolean on) {
        if (on) closedScroll = scroll.getScrollY();
        tuning = on;
        lastUsed = null;
        // A resize would otherwise glide away from the slider to the focused text field.
        scroll.setSmoothScrollingEnabled(!on);
        showParts();
        pad();
        findViewById(R.id.look).setPadding(dp(on ? 4 : 12), dp(on ? 2 : 12), dp(on ? 4 : 12), dp(on ? 2 : 12));
        View tryRow = findViewById(R.id.try_row);
        tryRow.setPadding(tryRow.getPaddingLeft(), on ? 0 : dp(8), tryRow.getPaddingRight(), 0);
        WindowInsetsController bars = getWindow().getInsetsController();
        if (bars != null) {
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if (on) bars.hide(WindowInsets.Type.statusBars());
            else bars.show(WindowInsets.Type.statusBars());
        }
        int y = on ? 0 : closedScroll;
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private SeekBar slider(int id, String key, int label, int min, int max) {
        View cell = findViewById(id);
        cell.<TextView>findViewById(R.id.label).setText(label);
        TextView value = cell.findViewById(R.id.value);
        SeekBar s = cell.findViewById(R.id.seek);
        s.setId(View.generateViewId());
        s.setContentDescription(getString(label));
        s.setMin(min);
        s.setMax(max);
        s.setKeyProgressIncrement(1);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int now, boolean user) {
                showValue(b, value, now);
                if (!user) return;
                lastUsed = b;
                prefs.edit().putInt(key, now).apply();
                if (b == vibration) feel(now);
            }
            @Override public void onStartTrackingTouch(SeekBar b) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                if (b == vibration) haptics.press();
                if (tuning) reveal();
            }
        });
        s.setProgress(Prefs.num(prefs, key));
        showValue(s, value, s.getProgress());
        return s;
    }

    private void feel(int percent) {
        haptics.strength(percent);
        long now = SystemClock.uptimeMillis();
        if (now - lastPulse < 150) return;
        lastPulse = now;
        haptics.press();
    }

    private void showValue(SeekBar s, TextView value, int now) {
        value.setText(now + "%");
        s.setStateDescription(now + "%");
    }

    private void reset() {
        SharedPreferences.Editor e = prefs.edit();
        for (String key : SLIDER_KEYS) e.remove(key);
        e.apply();
        for (int i = 0; i < seeks.length; i++) seeks[i].setProgress(Prefs.def(SLIDER_KEYS[i]), true);
        lastUsed = findViewById(R.id.reset);
    }

    // Left and right change a slider, so up and down have to reach every one of them.
    private void orderFocus() {
        View[] order = {seeks[0], seeks[1], seeks[2], seeks[3], seeks[4], findViewById(R.id.reset), field};
        for (int i = 1; i < order.length; i++) {
            order[i - 1].setNextFocusDownId(order[i].getId());
            order[i].setNextFocusUpId(order[i - 1].getId());
        }
        findViewById(R.id.open).setNextFocusDownId(seeks[0].getId());
        vibration.setNextFocusUpId(R.id.field);
    }

    private void toggle(int id, String key) {
        Switch s = findViewById(id);
        s.setChecked(prefs.getBoolean(key, false));
        s.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(key, on).apply());
    }
}
