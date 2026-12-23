package dev.splitkeyboard;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class KeyboardView extends View implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final int CHAR = 0, SHIFT = 1, DEL = 2, SPACE = 3, ENTER = 4, SYM = 5, ABC = 6, EMOJI = 7,
            TAB = 8, PREV = 9, NEXT = 10, SYM2 = 11;
    private static final int P_LETTERS = 0, P_SYM = 1, P_SYM2 = 2, P_EMOJI = 3;
    private static final float HALF = 5.5f;  // width of one half, in keys
    private static final int ROWS = 5, PER_PAGE = 30;
    private static final long LONG_PRESS = 350, REPEAT = 50, DOUBLE_TAP = 350;

    private static final String[] LETTERS = {"qwert", "yuiop", "asdfg", "hjklñ", "zxcv", "bnm"};
    private static final String[] SYMBOLS = {"@#€_&", "-+()/", "*\"':;", "!?¿¡%", "[]{}", "<>="};
    private static final String[] SYMBOLS2 = {"~`|\\^", "$£¥¢°", "«»“”…", "×÷±≠≈", "§©®™", "•–—"};

    private static final class Key {
        int code, side, arg;
        String label;
        String alts = "";
        final RectF r = new RectF();
    }

    private static final class Press {
        int id;
        Key key;
        float x, slideX;
        boolean done, sliding;
        String[] options;
        int pick;
        final RectF popup = new RectF();
        Runnable timer;
    }

    private final SplitIme ime;
    private final SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Key> keys = new ArrayList<>();
    private final List<Press> presses = new ArrayList<>();
    private final Rect left = new Rect(), right = new Rect();
    private float unit, row, head;
    private int page = P_LETTERS, emojiTab = 1, emojiPage, emojiPages = 1;
    private int shift;  // 0 off, 1 next letter, 2 locked
    private boolean shiftHeld, shiftUsed;
    private long lastShiftTap;

    KeyboardView(SplitIme ime) {
        super(ime);
        this.ime = ime;
        prefs = Prefs.get(ime);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    @Override protected void onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        cancelAll();
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (Prefs.RECENT.equals(key)) return;
        requestLayout();
        invalidate();
    }

    void start(boolean restarting) {
        if (!restarting) {
            page = P_LETTERS;
            shift = 0;
        }
        cancelAll();
        build();
    }

    void autoShift(boolean on) {
        if (shift == 2 || shiftHeld) return;
        shift = on ? 1 : 0;
        invalidate();
    }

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
        unit = Math.min(unit, (w * 0.98f - 2 * side) / (2 * HALF));
        row = shortSide * 0.108f * Prefs.num(prefs, Prefs.HEIGHT) / 100f;
        row = Math.min(row, m.heightPixels * 0.9f / (ROWS + 1.2f));
        head = row * 1.2f;
        float bottom = m.heightPixels * Prefs.num(prefs, Prefs.BOTTOM) / 100f;
        bottom = Math.min(bottom, m.heightPixels * 0.92f - head - ROWS * row);
        int h = Math.round(head + ROWS * row + Math.max(0, bottom));
        int half = Math.round(side + HALF * unit);
        int top = Math.round(head), end = Math.round(head + ROWS * row);
        left.set(0, top, half, end);
        right.set(w - half, top, w, end);
        setMeasuredDimension(w, h);
        build();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        // Android allows 200dp per edge; without it the back gesture steals the outer keys.
        int from = Math.max(left.top, left.bottom - Math.round(200 * getResources().getDisplayMetrics().density));
        setSystemGestureExclusionRects(Arrays.asList(new Rect(0, from, left.right, left.bottom),
                new Rect(right.left, from, right.right, right.bottom)));
    }

    // ---- layout ----

    private Key add(int side, int rowIndex, float x, float w, int code, String label) {
        Key k = new Key();
        k.code = code;
        k.side = side;
        k.label = label;
        float x0 = side == 0 ? left.right - HALF * unit : right.left;
        float y0 = left.top + rowIndex * row;
        k.r.set(x0 + x * unit, y0, x0 + (x + w) * unit, y0 + row);
        keys.add(k);
        return k;
    }

    private void addChars(int side, int rowIndex, float x, String chars) {
        for (int i = 0; i < chars.length(); i++) {
            String c = chars.substring(i, i + 1);
            add(side, rowIndex, x + i, 1, CHAR, c).alts = alternatives(c);
        }
    }

    private void build() {
        keys.clear();
        if (unit <= 0) return;
        if (page == P_EMOJI) {
            buildEmoji();
        } else {
            String[] s = page == P_LETTERS ? LETTERS : page == P_SYM ? SYMBOLS : SYMBOLS2;
            addChars(0, 0, 0, "12345");
            addChars(1, 0, 0, "67890");
            addChars(0, 1, 0.25f, s[0]);
            addChars(1, 1, 0.25f, s[1]);
            addChars(0, 2, 0.5f, s[2]);
            addChars(1, 2, 0.5f, s[3]);
            if (page == P_LETTERS) add(0, 3, 0, 1, SHIFT, "⇧");
            else add(0, 3, 0, 1, SYM2, page == P_SYM ? "1/2" : "2/2");
            addChars(0, 3, 1, s[4]);
            addChars(1, 3, 1, s[5]);
            add(1, 3, 4, 1.5f, DEL, "⌫");
            if (page == P_LETTERS) add(0, 4, 0, 1.25f, SYM, "?123");
            else add(0, 4, 0, 1.25f, ABC, "ABC");
            add(0, 4, 1.25f, 1, EMOJI, "☺");
            addChars(0, 4, 2.25f, ",");
            add(0, 4, 3.25f, 2.25f, SPACE, "");
            add(1, 4, 0, 2.5f, SPACE, "");
            addChars(1, 4, 2.5f, ".");
            add(1, 4, 3.5f, 2, ENTER, "⏎");
        }
        invalidate();
    }

    private void buildEmoji() {
        List<String> set = Emoji.set(emojiTab, prefs.getString(Prefs.RECENT, ""));
        emojiPages = Math.max(1, (set.size() + PER_PAGE - 1) / PER_PAGE);
        emojiPage = Math.min(emojiPage, emojiPages - 1);
        float w = HALF / 5;
        for (int i = 0; i < 10; i++) add(i / 5, 0, (i % 5) * w, w, TAB, Emoji.TABS[i]).arg = i;
        for (int i = 0; i < PER_PAGE; i++) {
            int at = emojiPage * PER_PAGE + i;
            if (at >= set.size()) break;
            int col = i % 10;
            add(col / 5, 1 + i / 10, (col % 5) * w, w, CHAR, set.get(at)).arg = 1;
        }
        add(0, 4, 0, 1.5f, ABC, "ABC");
        add(0, 4, 1.5f, 2.5f, SPACE, "");
        add(0, 4, 4, 1.5f, PREV, "◀");
        add(1, 4, 0, 1.5f, NEXT, "▶");
        add(1, 4, 1.5f, 2, DEL, "⌫");
        add(1, 4, 3.5f, 2, ENTER, "⏎");
    }

    private static String alternatives(String c) {
        switch (c) {
            case "a": return "áàäâãåæª";
            case "e": return "éèëê€";
            case "i": return "íìïî";
            case "o": return "óòöôõøœº";
            case "u": return "úüùû";
            case "n": return "ñ";
            case "c": return "ç";
            case "s": return "ß";
            case "y": return "ýÿ";
            case ".": return "?!¿¡:…";
            case ",": return ";'\"-";
            case "?": return "¿";
            case "!": return "¡";
            case "1": return "!¹½";
            case "2": return "@\"²";
            case "3": return "#·³";
            case "4": return "$€";
            case "5": return "%";
            case "6": return "&";
            case "7": return "/";
            case "8": return "(*";
            case "9": return ")";
            case "0": return "=°";
            default: return "";
        }
    }

    // ---- drawing ----

    private boolean upper() { return page == P_LETTERS && (shift != 0 || shiftHeld); }

    private String cased(String s) {
        if (!upper() || s.length() != 1 || s.equals("ß") || s.equals("ª") || s.equals("º")) return s;
        return s.toUpperCase(Locale.ROOT);
    }

    private static int alpha(int color, float a) { return (Math.round(255 * a) << 24) | (color & 0xFFFFFF); }

    private void label(Canvas c, String s, float cx, float cy, float size, int color) {
        text.setTextSize(size);
        text.setColor(color);
        c.drawText(s, cx, cy - (text.ascent() + text.descent()) / 2, text);
    }

    @Override protected void onDraw(Canvas c) {
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        float a = Prefs.num(prefs, Prefs.OPACITY) / 100f;
        int ink = dark ? 0xFFFFFFFF : 0xFF1B1F22;
        int letter = dark ? 0x3A4146 : 0xFFFFFF, special = dark ? 0x23292D : 0xCDD4D9;
        int accent = dark ? 0x2E8B80 : 0x7FD1C7;
        float gap = unit * 0.035f, round = unit * 0.13f;
        for (Key k : keys) {
            boolean pressed = false;
            for (Press p : presses) pressed |= !p.done && p.key == k;
            boolean on = pressed || (k.code == SHIFT && (shift != 0 || shiftHeld))
                    || (k.code == TAB && k.arg == emojiTab);
            boolean plain = k.code == CHAR || k.code == SPACE;
            fill.setColor(alpha(on ? accent : plain ? letter : special, on ? Math.max(a, 0.9f) : a));
            c.drawRoundRect(k.r.left + gap, k.r.top + gap, k.r.right - gap, k.r.bottom - gap, round, round, fill);
            boolean dim = (k.code == PREV && emojiPage == 0) || (k.code == NEXT && emojiPage >= emojiPages - 1);
            float size = k.label.length() > 2 && k.code != CHAR && k.code != TAB ? 0.3f : 0.46f;
            String s = k.code == CHAR ? cased(k.label) : k.code == SHIFT && shift == 2 ? "⇪" : k.label;
            label(c, s, k.r.centerX(), k.r.centerY(), Math.min(unit, row) * size, dim ? alpha(ink, 0.3f) : ink);
        }
        for (Press p : presses) {
            if (p.done || p.key.code != CHAR) continue;
            int n = p.options == null ? 1 : p.options.length;
            if (p.options == null) place(p, 1);
            fill.setColor(alpha(special, 1));
            c.drawRoundRect(p.popup, round, round, fill);
            for (int i = 0; i < n; i++) {
                float x = p.popup.left + i * unit;
                if (p.options != null && i == p.pick) {
                    fill.setColor(alpha(accent, 1));
                    c.drawRoundRect(x, p.popup.top, x + unit, p.popup.bottom, round, round, fill);
                }
                String s = cased(p.options == null ? p.key.label : p.options[i]);
                label(c, s, x + unit / 2, p.popup.centerY(), Math.min(unit, row) * 0.62f, ink);
            }
        }
    }

    private void place(Press p, int n) {
        float w = n * unit;
        float x = Math.max(0, Math.min(p.key.r.centerX() - unit / 2, getWidth() - w));
        p.popup.set(x, p.key.r.top - row * 1.1f, x + w, p.key.r.top - row * 0.1f);
    }

    // ---- touch ----

    private Key nearest(float x, float y) {
        int side = x < getWidth() / 2f ? 0 : 1;
        Key best = null;
        float min = Float.MAX_VALUE;
        for (Key k : keys) {
            if (k.side != side) continue;
            float dx = Math.max(0, Math.max(k.r.left - x, x - k.r.right));
            float dy = Math.max(0, Math.max(k.r.top - y, y - k.r.bottom));
            float d = dx * dx + dy * dy;
            if (d < min) {
                min = d;
                best = k;
            }
        }
        return best;
    }

    private Press find(int id) {
        for (Press p : presses) if (p.id == id) return p;
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancelAll();
                down(e.getPointerId(i), e.getX(i), e.getY(i));
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                down(e.getPointerId(i), e.getX(i), e.getY(i));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int n = 0; n < e.getPointerCount(); n++) {
                    Press p = find(e.getPointerId(n));
                    if (p != null && !p.done) move(p, e.getX(n), e.getY(n));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                Press p = find(e.getPointerId(i));
                if (p != null) {
                    release(p);
                    presses.remove(p);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelAll();
                break;
        }
        invalidate();
        return true;
    }

    private void down(int id, float x, float y) {
        // Fast typing overlaps the thumbs: finish the earlier key first so letters keep their order.
        for (Press p : presses) if (p.key.code != SHIFT && p.key.code != DEL) release(p);
        Key k = nearest(x, y);
        if (k == null) return;
        Press p = new Press();
        p.id = id;
        p.key = k;
        p.x = x;
        presses.add(p);
        if (k.code == SHIFT) {
            shiftHeld = true;
            shiftUsed = false;
        } else if (k.code == DEL) {
            ime.backspace();
            p.timer = new Runnable() {
                @Override public void run() {
                    ime.backspace();
                    handler.postDelayed(this, REPEAT);
                }
            };
            handler.postDelayed(p.timer, LONG_PRESS);
        } else {
            startLongPress(p);
        }
    }

    private void startLongPress(Press p) {
        if (p.timer != null) handler.removeCallbacks(p.timer);
        p.timer = () -> longPress(p);
        handler.postDelayed(p.timer, LONG_PRESS);
    }

    private void longPress(Press p) {
        if (p.done) return;
        if (p.key.code == CHAR && !p.key.alts.isEmpty()) {
            p.options = p.key.alts.split("");
            place(p, p.options.length);
            p.pick = option(p, p.x);
        } else if (p.key.code == EMOJI) {
            p.done = true;
            ime.pickKeyboard();
        } else if (p.key.code == SYM) {
            p.done = true;
            ime.openSettings();
        }
        invalidate();
    }

    private int option(Press p, float x) {
        return Math.max(0, Math.min(p.options.length - 1, (int) Math.floor((x - p.popup.left) / unit)));
    }

    private void move(Press p, float x, float y) {
        if (p.options != null) {
            p.pick = option(p, x);
        } else if (p.key.code == SPACE) {
            if (!p.sliding && Math.abs(x - p.x) > unit * 0.4f) {
                p.sliding = true;
                p.slideX = x;
            }
            float step = unit * 0.25f;
            while (p.sliding && Math.abs(x - p.slideX) >= step) {
                int dir = x < p.slideX ? -1 : 1;
                ime.moveCursor(dir);
                p.slideX += dir * step;
            }
        } else if (p.key.code == CHAR) {
            float slop = unit * 0.3f;
            RectF r = p.key.r;
            if (x < r.left - slop || x > r.right + slop || y < r.top - slop || y > r.bottom + slop) {
                Key k = nearest(x, y);
                if (k != null && k != p.key && k.code == CHAR && k.side == p.key.side) {
                    p.key = k;
                    startLongPress(p);
                }
            }
            p.x = x;
        }
    }

    private void release(Press p) {
        if (p.timer != null) handler.removeCallbacks(p.timer);
        if (p.done) return;
        p.done = true;
        Key k = p.key;
        switch (k.code) {
            case CHAR:
                ime.type(cased(p.options == null ? k.label : p.options[p.pick]));
                if (page == P_EMOJI) remember(k.label);
                if (shiftHeld) shiftUsed = true;
                else if (shift == 1) shift = 0;
                break;
            case SHIFT:
                shiftHeld = false;
                long now = SystemClock.uptimeMillis();
                if (shiftUsed || shift == 2) shift = 0;
                else if (now - lastShiftTap < DOUBLE_TAP) shift = 2;
                else shift = shift == 0 ? 1 : 0;
                lastShiftTap = shiftUsed ? 0 : now;
                break;
            case SPACE: if (!p.sliding) ime.type(" "); break;
            case ENTER: ime.enter(); break;
            case SYM: show(P_SYM); break;
            case SYM2: show(page == P_SYM ? P_SYM2 : P_SYM); break;
            case ABC: show(P_LETTERS); break;
            case EMOJI: show(P_EMOJI); break;
            case TAB: emojiTab = k.arg; emojiPage = 0; build(); break;
            case PREV: if (emojiPage > 0) emojiPage--; build(); break;
            case NEXT: if (emojiPage < emojiPages - 1) emojiPage++; build(); break;
        }
    }

    private void show(int to) {
        page = to;
        if (shift == 1) shift = 0;
        build();
    }

    private void remember(String e) {
        List<String> all = new ArrayList<>(Arrays.asList(prefs.getString(Prefs.RECENT, "").split(" ")));
        all.remove("");
        all.remove(e);
        all.add(0, e);
        prefs.edit().putString(Prefs.RECENT, String.join(" ", all.subList(0, Math.min(PER_PAGE, all.size())))).apply();
    }

    void cancelAll() {
        for (Press p : presses) if (p.timer != null) handler.removeCallbacks(p.timer);
        presses.clear();
        shiftHeld = false;
        invalidate();
    }
}
