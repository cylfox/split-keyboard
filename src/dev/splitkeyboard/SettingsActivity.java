package dev.splitkeyboard;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    private LinearLayout list;
    private SharedPreferences prefs;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Prefs.get(this);
        fill();
    }

    private void fill() {
        float dp = getResources().getDisplayMetrics().density;
        int screen = getResources().getDisplayMetrics().widthPixels;
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        // Room to scroll every control clear of the open keyboard.
        list.setPadding(Math.round(16 * dp), Math.round(8 * dp), Math.round(16 * dp),
                Math.round(getResources().getDisplayMetrics().heightPixels * 0.7f));
        EditText field = new EditText(this);
        field.setHint(R.string.try_here);
        list.addView(field);
        button(R.string.enable, v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button(R.string.choose, v -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        slider(R.string.key_width, Prefs.WIDTH, 70, 125);
        slider(R.string.key_height, Prefs.HEIGHT, 70, 130);
        slider(R.string.bottom, Prefs.BOTTOM, 0, 40);
        slider(R.string.side, Prefs.SIDE, 0, 15);
        slider(R.string.opacity, Prefs.OPACITY, 30, 100);
        check(R.string.lift, Prefs.LIFT);
        check(R.string.autocap, Prefs.AUTOCAP);
        button(R.string.reset, v -> {
            prefs.edit().remove(Prefs.WIDTH).remove(Prefs.HEIGHT).remove(Prefs.BOTTOM).remove(Prefs.SIDE)
                    .remove(Prefs.OPACITY).apply();
            fill();
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list, new FrameLayout.LayoutParams(Math.min(screen, Math.round(520 * dp)),
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        setContentView(scroll);
    }

    private void button(int label, View.OnClickListener run) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(run);
        list.addView(b);
    }

    private void check(int label, String key) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setChecked(prefs.getBoolean(key, false));
        c.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(key, on).apply());
        list.addView(c);
    }

    private void slider(int label, String key, int min, int max) {
        TextView t = new TextView(this);
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(Prefs.num(prefs, key));
        t.setText(getString(label) + ": " + s.getProgress() + "%");
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int value, boolean user) {
                t.setText(getString(label) + ": " + value + "%");
                if (user) prefs.edit().putInt(key, value).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        list.addView(t);
        list.addView(s);
    }
}
