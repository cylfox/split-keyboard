package dev.splitkeyboard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RecordingCanvas;
import android.graphics.Region;
import android.graphics.RenderNode;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class KeyboardView extends View implements SharedPreferences.OnSharedPreferenceChangeListener, Keys.Ui {
    private static final float FADE = 90;

    private static final class Ghost {
        Keys.Key key;
        String text;
        long at;
    }

    private final SharedPreferences prefs;
    private final Keys keys;
    private final Haptics haptics;
    private boolean vibrate;
    private final Handler timers = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) { keys.timer((Keys.Press) m.obj, SystemClock.uptimeMillis()); }
    };
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface normal = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Rect left = new Rect(), right = new Rect();
    private final List<String> recent = new ArrayList<>();

    // One recorded picture per page (letters twice, for each case); a touch only draws the pressed keys on top.
    private final RenderNode[] pictures = new RenderNode[5];
    private final boolean[] stale = {true, true, true, true, true};
    private final Ghost[] ghosts = new Ghost[8];
    private int nextGhost;

    private final int ink, letter, special, accent, accentPressed, bubble, border, haloColor;
    private float opacity = 1, unit, row;
    private int halo, enterIcon = Icons.RETURN;

    KeyboardView(SplitIme ime) {
        super(ime);
        prefs = Prefs.get(ime);
        keys = new Keys(ime, this);
        haptics = new Haptics(ime);
        vibrate = prefs.getBoolean(Prefs.VIBRATE, true);
        for (String e : prefs.getString(Prefs.RECENT, "").split(" ")) if (!e.isEmpty()) recent.add(e);
        for (int i = 0; i < pictures.length; i++) pictures[i] = new RenderNode("page" + i);
        for (int i = 0; i < ghosts.length; i++) ghosts[i] = new Ghost();
        text.setTextAlign(Paint.Align.CENTER);
        text.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        ink = dark ? 0xFFF4F7F8 : 0xFF171B1E;
        letter = dark ? 0xFF343B41 : 0xFFFFFFFF;
        special = dark ? 0xFF20262A : 0xFFD0D7DC;
        accent = dark ? 0xFF21796C : 0xFF8FD8CE;
        accentPressed = dark ? 0xFF2F9A8A : 0xFF5CBDB0;
        bubble = dark ? 0xFF4A545B : 0xFFFFFFFF;
        border = dark ? 0x26FFFFFF : 0x33000000;
        haloColor = dark ? 0xFF000000 : 0xFFFFFFFF;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    @Override protected void onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        keys.cancelAll();
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (Prefs.RECENT.equals(key)) return;
        vibrate = p.getBoolean(Prefs.VIBRATE, true);
        requestLayout();
        invalidate();
    }

    void start(boolean restarting, int icon) {
        if (icon != enterIcon) {
            enterIcon = icon;
            redrawPages();
        }
        // Some apps restart the same field after every letter, often with the next key already down.
        if (!restarting) keys.newField();
    }

    Keys keys() { return keys; }

    int keysTop() { return left.top; }

    void touchRegion(Region out) {
        out.set(left);
        out.op(right, Region.Op.UNION);
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        int w = MeasureSpec.getSize(wSpec);
        if (w == 0) w = m.widthPixels;
        float longSide = Math.max(m.widthPixels, m.heightPixels);
        float shortSide = Math.min(m.widthPixels, m.heightPixels);
        float side = w * Prefs.num(prefs, Prefs.SIDE) / 100f;
        unit = longSide * 0.066f * Prefs.num(prefs, Prefs.WIDTH) / 100f;
        unit = Math.min(unit, (w * 0.98f - 2 * side) / (2 * Keys.HALF));
        row = shortSide * 0.108f * Prefs.num(prefs, Prefs.HEIGHT) / 100f;
        row = Math.min(row, m.heightPixels * 0.9f / (Keys.ROWS + 1.2f));
        float head = row * 1.2f;
        float bottom = m.heightPixels * Prefs.num(prefs, Prefs.BOTTOM) / 100f;
        bottom = Math.min(bottom, m.heightPixels * 0.92f - head - Keys.ROWS * row);
        int h = Math.round(head + Keys.ROWS * row + Math.max(0, bottom)) + buttonBar();
        int half = Math.round(side + Keys.HALF * unit);
        int top = Math.round(head), end = Math.round(head + Keys.ROWS * row);
        left.set(0, top, half, end);
        right.set(w - half, top, w, end);
        opacity = Prefs.num(prefs, Prefs.OPACITY) / 100f;
        halo = fade(haloColor, Math.max(0, Math.min(0.9f, (0.92f - opacity) * 1.8f)));
        setMeasuredDimension(w, h);
        keys.layout(w, unit, row, half - Keys.HALF * unit, w - half, top);
        pageTurned();
        redrawPages();
    }

    static boolean gestures(Context c) {
        return Settings.Secure.getInt(c.getContentResolver(), "navigation_mode", 0) == 2;
    }

    /** Height to keep free for back/home/recents buttons; a gesture bar takes no taps, so keys may cover it. */
    private int buttonBar() {
        WindowInsets in = getRootWindowInsets();
        return in == null || gestures(getContext()) ? 0 : in.getInsets(WindowInsets.Type.navigationBars()).bottom;
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        requestLayout();
        return super.onApplyWindowInsets(in);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        // Android allows 200dp per edge; without it the back gesture steals the outer keys.
        int from = Math.max(left.top, left.bottom - Math.round(200 * getResources().getDisplayMetrics().density));
        setSystemGestureExclusionRects(Arrays.asList(new Rect(0, from, left.right, left.bottom),
                new Rect(right.left, from, right.right, right.bottom)));
    }

    // ---- drawing ----

    private void redrawPages() {
        Arrays.fill(stale, true);
        invalidate();
    }

    private static int fade(int color, float a) { return (Math.round((color >>> 24) * a) << 24) | (color & 0xFFFFFF); }

    @Override protected void onDraw(Canvas c) {
        if (unit <= 0) return;
        int slot = keys.page == Keys.P_LETTERS ? (keys.upper() ? 1 : 0) : keys.page + 1;
        if (c.isHardwareAccelerated()) {
            RenderNode node = pictures[slot];
            if (stale[slot] || !node.hasDisplayList()) {
                node.setPosition(0, 0, getWidth(), getHeight());
                RecordingCanvas to = node.beginRecording(getWidth(), getHeight());
                try {
                    drawPage(to);
                } finally {
                    node.endRecording();
                }
                stale[slot] = false;
            }
            c.drawRenderNode(node);
        } else {
            drawPage(c);
        }
        drawShift(c);
        long now = SystemClock.uptimeMillis();
        boolean fading = false;
        for (int i = 0; i < ghosts.length; i++) {
            Ghost g = ghosts[i];
            if (g.key == null) continue;
            float a = 1 - (now - g.at) / FADE;
            if (a <= 0) {
                g.key = null;
                continue;
            }
            fading = true;
            drawPressed(c, g.key, g.text, a);
            if (g.key.code == Keys.CHAR) drawBubble(c, g.key, g.text, Math.min(1, a * 2));
        }
        for (int i = 0; i < keys.presses.size(); i++) {
            Keys.Press p = keys.presses.get(i);
            if (p.lit && p.code != Keys.SHIFT) drawPressed(c, p.key, p.text(), 1);
        }
        for (int i = 0; i < keys.presses.size(); i++) {
            Keys.Press p = keys.presses.get(i);
            if (!p.lit || p.key.code != Keys.CHAR) continue;
            if (p.options == null) drawBubble(c, p.key, p.text(), 1);
            else drawOptions(c, p);
        }
        if (fading) postInvalidateOnAnimation();
    }

    private void drawPage(Canvas c) {
        List<Keys.Key> all = keys.keys();
        boolean upper = keys.upper();
        for (int i = 0; i < all.size(); i++) {
            Keys.Key k = all.get(i);
            boolean on = (k.code == Keys.TAB && k.arg == keys.emojiTab)
                    || (k.code == Keys.ENTER && enterIcon != Icons.RETURN);
            int back = on ? accent : k.code == Keys.CHAR || k.code == Keys.SPACE ? letter : special;
            boolean end = (k.code == Keys.PREV && keys.emojiPage == 0)
                    || (k.code == Keys.NEXT && keys.emojiPage >= keys.emojiPages - 1);
            if (k.code == Keys.SHIFT) continue;
            drawBack(c, k, fade(back, opacity), true);
            drawFace(c, k, upper ? k.upper : k.label, end ? 0.3f : k.code == Keys.SPACE ? 0.6f : 1, halo);
        }
    }

    private void drawShift(Canvas c) {
        List<Keys.Key> all = keys.keys();
        for (int i = 0; i < all.size(); i++) {
            Keys.Key k = all.get(i);
            if (k.code != Keys.SHIFT) continue;
            boolean locked = keys.shift == 2;
            // Locked is inverted, so it cannot be mistaken for one capital.
            drawBack(c, k, locked ? ink : keys.upper() ? accent : fade(special, opacity), true);
            Icons.draw(c, icon(k), k.cx(), k.cy(), Math.min(unit, row) * 0.5f, line, locked ? letter : ink,
                    keys.upper() ? 0 : halo);
        }
    }

    private void drawBack(Canvas c, Keys.Key k, int color, boolean edge) {
        float gap = unit * 0.035f, round = unit * 0.14f;
        fill.setColor(color);
        c.drawRoundRect(k.l + gap, k.t + gap, k.r - gap, k.b - gap, round, round, fill);
        if (!edge) return;
        float w = Math.max(1, unit * 0.012f);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(w);
        line.setColor(border);
        c.drawRoundRect(k.l + gap + w / 2, k.t + gap + w / 2, k.r - gap - w / 2, k.b - gap - w / 2, round, round, line);
    }

    private void drawFace(Canvas c, Keys.Key k, String s, float a, int outline) {
        float size = Math.min(unit, row);
        int icon = icon(k);
        if (icon >= 0) {
            Icons.draw(c, icon, k.cx(), k.cy(), size * 0.5f, line, fade(ink, a), fade(outline, a));
            return;
        }
        boolean word = k.code != Keys.CHAR && k.code != Keys.TAB;
        drawText(c, s, k.cx(), k.cy(), size * (word ? 0.31f : 0.47f), word ? medium : normal, fade(ink, a),
                k.arg == 1 || k.code == Keys.TAB ? 0 : fade(outline, a));
    }

    private int icon(Keys.Key k) {
        switch (k.code) {
            case Keys.SHIFT:
                return keys.shift == 2 ? Icons.SHIFT_LOCK : keys.upper() ? Icons.SHIFT_ON : Icons.SHIFT;
            case Keys.DEL: return Icons.DELETE;
            case Keys.SPACE: return Icons.SPACE;
            case Keys.ENTER: return enterIcon;
            case Keys.EMOJI: return Icons.EMOJI;
            case Keys.PREV: return Icons.LEFT;
            case Keys.NEXT: return Icons.RIGHT;
            default: return -1;
        }
    }

    private void drawText(Canvas c, String s, float cx, float cy, float size, Typeface face, int color, int outline) {
        text.setTypeface(face);
        text.setTextSize(size);
        float y = cy - (text.ascent() + text.descent()) / 2;
        if (outline >>> 24 != 0) {
            text.setStyle(Paint.Style.STROKE);
            text.setStrokeWidth(size * 0.11f);
            text.setColor(outline);
            c.drawText(s, cx, y, text);
            text.setStyle(Paint.Style.FILL);
        }
        text.setColor(color);
        c.drawText(s, cx, y, text);
    }

    private void drawPressed(Canvas c, Keys.Key k, String s, float a) {
        boolean lit = k.code == Keys.ENTER && enterIcon != Icons.RETURN;
        drawBack(c, k, fade(lit ? accentPressed : accent, a), false);
        drawFace(c, k, s, a, 0);
    }

    private void drawCard(Canvas c, float l, float t, float r, float b, float a) {
        float round = unit * 0.16f, drop = unit * 0.03f;
        fill.setColor(fade(0x40000000, a));
        c.drawRoundRect(l - drop / 2, t + drop, r + drop / 2, b + drop, round, round, fill);
        fill.setColor(fade(bubble, a));
        c.drawRoundRect(l, t, r, b, round, round, fill);
    }

    private void drawBubble(Canvas c, Keys.Key k, String s, float a) {
        float half = unit * 0.56f;
        float cx = Math.max(half, Math.min(k.cx(), getWidth() - half));
        float t = k.t - row * 1.14f, b = k.t - row * 0.06f;
        drawCard(c, cx - half, t, cx + half, b, a);
        drawText(c, s, cx, (t + b) / 2, Math.min(unit, row) * 0.68f, normal, fade(ink, a), 0);
    }

    private void drawOptions(Canvas c, Keys.Press p) {
        float t = p.key.t - row * 1.14f, b = p.key.t - row * 0.06f, in = unit * 0.06f;
        drawCard(c, p.popup, t, p.popup + p.options.length * unit, b, 1);
        for (int i = 0; i < p.options.length; i++) {
            float x = p.popup + p.column(i) * unit;
            if (i == p.pick) {
                fill.setColor(accent);
                c.drawRoundRect(x + in, t + in, x + unit - in, b - in, unit * 0.12f, unit * 0.12f, fill);
            }
            drawText(c, p.options[i], x + unit / 2, (t + b) / 2, Math.min(unit, row) * 0.58f, normal, ink, 0);
        }
    }

    // ---- Keys.Ui ----

    @Override public void timer(Keys.Press p, long at) {
        timers.removeMessages(0, p);
        timers.sendMessageAtTime(timers.obtainMessage(0, p), at);
    }

    @Override public void cancelTimer(Keys.Press p) { timers.removeMessages(0, p); }

    @Override public void changed() { invalidate(); }

    @Override public void pageTurned() {
        stale[Keys.P_EMOJI + 1] = true;
        for (int i = 0; i < ghosts.length; i++) ghosts[i].key = null;
    }

    @Override public void fade(Keys.Key k, String s) {
        if (k.code == Keys.SHIFT || !ValueAnimator.areAnimatorsEnabled()) return;
        Ghost g = ghosts[nextGhost];
        nextGhost = (nextGhost + 1) % ghosts.length;
        g.key = k;
        g.text = s;
        g.at = SystemClock.uptimeMillis();
    }

    @Override public String[] emoji(int tab) { return tab == 0 ? recent.toArray(new String[0]) : Emoji.set(tab); }

    @Override public void remember(String e) {
        recent.remove(e);
        recent.add(0, e);
        if (recent.size() > Keys.PER_PAGE) recent.remove(Keys.PER_PAGE);
        prefs.edit().putString(Prefs.RECENT, String.join(" ", recent)).apply();
    }

    // ---- touch ----

    @Override public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        long t = e.getEventTime();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(e);
                if (vibrate) haptics.press();
                keys.cancelAll();
                keys.down(e.getPointerId(i), e.getX(i), e.getY(i), t);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (vibrate) haptics.press();
                keys.down(e.getPointerId(i), e.getX(i), e.getY(i), t);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int n = 0; n < e.getPointerCount(); n++) keys.move(e.getPointerId(n), e.getX(n), e.getY(n), t);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                keys.up(e.getPointerId(i), e.getX(i), e.getY(i), t, (e.getFlags() & MotionEvent.FLAG_CANCELED) != 0);
                break;
            case MotionEvent.ACTION_CANCEL:
                keys.cancelAll();
                break;
        }
        return true;
    }
}
