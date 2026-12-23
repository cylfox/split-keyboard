package dev.splitkeyboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Key layout, touch and shift logic. No Android classes, so test/KeysTest.java runs on a PC. */
final class Keys {
    static final int CHAR = 0, SHIFT = 1, DEL = 2, SPACE = 3, ENTER = 4, SYM = 5, ABC = 6, EMOJI = 7, TAB = 8,
            PREV = 9, NEXT = 10, SYM2 = 11;
    static final int P_LETTERS = 0, P_SYM = 1, P_SYM2 = 2, P_EMOJI = 3;
    static final float HALF = 5.5f;  // width of one half, in keys
    static final int ROWS = 5, PER_PAGE = 30;
    static final long HOLD_CHAR = 300, HOLD_DEL = 350, HOLD_PAGE = 500, DOUBLE_TAP = 350, ROLL = 100;

    interface Editor {
        void type(String s);
        void backspace();
        void enter(boolean lineBreak);
        void moveCursor(int steps, boolean first);
        void pickKeyboard();
        void openSettings();
    }

    interface Ui {
        void timer(Press p, long at);
        void cancelTimer(Press p);
        void changed();
        void pageTurned();
        void fade(Key k, String text);
        String[] emoji(int tab);
        void remember(String emoji);
    }

    static final class Key {
        int code, side, arg;
        float l, t, r, b;
        String label, upper;
        String[] alts, upperAlts;

        float cx() { return (l + r) / 2; }
        float cy() { return (t + b) / 2; }

        boolean near(float x, float y, float slop) {
            return x >= l - slop && x <= r + slop && y >= t - slop && y <= b + slop;
        }
    }

    static final class Press {
        int id, code, pick, steps, repeats;
        Key key;
        float x, y, x0, slideX, openX, popup;
        long downAt, since;
        boolean done, lit, upper, sliding;
        String[] options;

        String text() { return options != null ? options[pick] : upper ? key.upper : key.label; }

        /** Column of an option: the first one sits over the key and the rest run towards the gap. */
        int column(int option) { return key.side == 0 ? option : options.length - 1 - option; }
    }

    private static final String[][] CHARS = {
        {"qwert", "yuiop", "asdfg", "hjklñ", "zxcv", "bnm"},
        {"@#€_&", "-+()/", "*\"':;", "!?¿¡%", "[]{}", "<>="},
        {"~`|\\^", "$£¥¢°", "«»“”…", "×÷±≠≈", "§©®™", "•–—"}};

    final ArrayList<Press> presses = new ArrayList<>();
    int page = P_LETTERS, emojiTab = 1, emojiPage, emojiPages = 1;
    int shift;  // 0 off, 1 next letter, 2 locked
    boolean held;
    float unit, row;

    private final Editor editor;
    private final Ui ui;
    private final ArrayList<Press> pool = new ArrayList<>();
    private final List<List<Key>> pages = new ArrayList<>();
    private float width, leftX, rightX, top;
    private boolean used;    // the held shift already served as a chord
    private boolean manual;  // the user chose the shift state; automatic capitals must not undo it
    private long lastTap;

    Keys(Editor editor, Ui ui) {
        this.editor = editor;
        this.ui = ui;
        for (int i = 0; i < 4; i++) pages.add(new ArrayList<>());
    }

    List<Key> keys() { return pages.get(page); }

    boolean upper() { return page == P_LETTERS && (shift != 0 || held); }

    // ---- layout ----

    void layout(float width, float unit, float row, float leftX, float rightX, float top) {
        this.width = width;
        this.unit = unit;
        this.row = row;
        this.leftX = leftX;
        this.rightX = rightX;
        this.top = top;
        for (int p = P_LETTERS; p <= P_SYM2; p++) build(p);
        if (page == P_EMOJI) buildEmoji();
    }

    private Key add(List<Key> to, int side, int rowIndex, float x, float w, int code, String label) {
        Key k = new Key();
        k.code = code;
        k.side = side;
        k.label = k.upper = label;
        k.l = (side == 0 ? leftX : rightX) + x * unit;
        k.r = k.l + w * unit;
        k.t = top + rowIndex * row;
        k.b = k.t + row;
        to.add(k);
        return k;
    }

    private void addChars(List<Key> to, int side, int rowIndex, float x, String chars) {
        for (int i = 0; i < chars.length(); i++) {
            String c = chars.substring(i, i + 1);
            Key k = add(to, side, rowIndex, x + i, 1, CHAR, c);
            k.upper = upper(c);
            String alts = alternatives(c);
            if (alts.isEmpty()) continue;
            k.alts = new String[alts.length()];
            k.upperAlts = new String[alts.length()];
            for (int n = 0; n < k.alts.length; n++) {
                k.alts[n] = alts.substring(n, n + 1);
                k.upperAlts[n] = upper(k.alts[n]);
            }
        }
    }

    private static String upper(String s) {
        return s.equals("ß") || s.equals("ª") || s.equals("º") ? s : s.toUpperCase(Locale.ROOT);
    }

    private void build(int p) {
        List<Key> to = pages.get(p);
        to.clear();
        String[] s = CHARS[p];
        addChars(to, 0, 0, 0, "12345");
        addChars(to, 1, 0, 0, "67890");
        addChars(to, 0, 1, 0.25f, s[0]);
        addChars(to, 1, 1, 0.25f, s[1]);
        addChars(to, 0, 2, 0.5f, s[2]);
        addChars(to, 1, 2, 0.5f, s[3]);
        if (p == P_LETTERS) add(to, 0, 3, 0, 1, SHIFT, "");
        else add(to, 0, 3, 0, 1, SYM2, p == P_SYM ? "1/2" : "2/2");
        addChars(to, 0, 3, 1, s[4]);
        addChars(to, 1, 3, 1, s[5]);
        add(to, 1, 3, 4, 1.5f, DEL, "");
        if (p == P_LETTERS) add(to, 0, 4, 0, 1.25f, SYM, "?123");
        else add(to, 0, 4, 0, 1.25f, ABC, "ABC");
        add(to, 0, 4, 1.25f, 1, EMOJI, "");
        addChars(to, 0, 4, 2.25f, ",");
        add(to, 0, 4, 3.25f, 2.25f, SPACE, "");
        add(to, 1, 4, 0.75f, 2.25f, SPACE, "");
        addChars(to, 1, 4, 3, ".");
        add(to, 1, 4, 4, 1.5f, ENTER, "");
    }

    private void buildEmoji() {
        List<Key> to = pages.get(P_EMOJI);
        to.clear();
        String[] set = ui.emoji(emojiTab);
        emojiPages = Math.max(1, (set.length + PER_PAGE - 1) / PER_PAGE);
        emojiPage = Math.min(emojiPage, emojiPages - 1);
        float w = HALF / 5;
        for (int i = 0; i < 10; i++) add(to, i / 5, 0, (i % 5) * w, w, TAB, Emoji.TABS[i]).arg = i;
        for (int i = 0, at = emojiPage * PER_PAGE; i < PER_PAGE && at + i < set.length; i++) {
            int col = i % 10;
            add(to, col / 5, 1 + i / 10, (col % 5) * w, w, CHAR, set[at + i]).arg = 1;
        }
        add(to, 0, 4, 0, 1.5f, ABC, "ABC");
        add(to, 0, 4, 1.5f, 2.5f, SPACE, "");
        add(to, 0, 4, 4, 1.5f, PREV, "");
        add(to, 1, 4, 0, 1.5f, NEXT, "");
        add(to, 1, 4, 1.5f, 2.5f, DEL, "");
        add(to, 1, 4, 4, 1.5f, ENTER, "");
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

    // ---- state from the service ----

    /** A new field. Letters already under a thumb survive: one-digit code boxes move focus on every key. */
    void newField() {
        dropAllButLetters();
        page = P_LETTERS;
        shift = 0;
        manual = false;
        lastTap = 0;
        ui.pageTurned();
        ui.changed();
    }

    void dropAllButLetters() {
        for (int i = presses.size() - 1; i >= 0; i--) {
            Press p = presses.get(i);
            if (p.code != CHAR || p.options != null) drop(p);
        }
    }

    void cancelAll() {
        for (int i = presses.size() - 1; i >= 0; i--) drop(presses.get(i));
    }

    void autoShift(boolean on) {
        if (shift == 2 || held || manual) return;
        int to = on ? 1 : 0;
        if (shift == to) return;
        shift = to;
        // The app's answer can arrive after the next letter is already down.
        for (int i = 0; i < presses.size(); i++) {
            Press p = presses.get(i);
            if (p.code == CHAR && !p.done && p.options == null) p.upper = upper();
        }
        ui.changed();
    }

    // ---- touch ----

    private Key nearest(float x, float y) {
        int side = x < width / 2 ? 0 : 1;
        List<Key> keys = keys();
        Key best = null;
        float min = Float.MAX_VALUE;
        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            if (k.side != side) continue;
            float dx = Math.max(0, Math.max(k.l - x, x - k.r));
            float dy = Math.max(0, Math.max(k.t - y, y - k.b));
            float d = dx * dx + dy * dy;
            if (d < min) {
                min = d;
                best = k;
            }
        }
        return best;
    }

    private Press find(int id) {
        for (int i = 0; i < presses.size(); i++) if (presses.get(i).id == id) return presses.get(i);
        return null;
    }

    void down(int id, float x, float y, long t) {
        // Fast typing overlaps the thumbs: finish the earlier key first so letters keep their order.
        for (int i = 0; i < presses.size(); i++) {
            Press q = presses.get(i);
            if (q.code == SHIFT) continue;
            finish(q, t);
            if (q.lit) ui.fade(q.key, q.text());
            q.lit = false;
        }
        Key k = nearest(x, y);
        if (k == null) return;
        Press p = pool.isEmpty() ? new Press() : pool.remove(pool.size() - 1);
        p.id = id;
        p.code = k.code;
        p.key = k;
        p.x = p.x0 = x;
        p.y = y;
        p.downAt = p.since = t;
        p.pick = p.steps = p.repeats = 0;
        p.done = p.sliding = false;
        p.lit = true;
        p.options = null;
        p.upper = upper();
        presses.add(p);
        if (k.code != SHIFT && held) used = true;
        switch (k.code) {
            case CHAR: if (k.alts != null) ui.timer(p, t + HOLD_CHAR); break;
            case SHIFT: held = true; used = false; break;
            case DEL: editor.backspace(); ui.timer(p, t + HOLD_DEL); break;
            case SYM: turn(p, P_SYM); ui.timer(p, t + HOLD_PAGE); break;
            case EMOJI: case ENTER: ui.timer(p, t + HOLD_PAGE); break;
            case SYM2: turn(p, page == P_SYM ? P_SYM2 : P_SYM); break;
            case ABC: turn(p, P_LETTERS); break;
            case TAB: emojiTab = k.arg; emojiPage = 0; turn(p, P_EMOJI); break;
            case PREV: if (emojiPage > 0) emojiPage--; turn(p, P_EMOJI); break;
            case NEXT: if (emojiPage < emojiPages - 1) emojiPage++; turn(p, P_EMOJI); break;
        }
        ui.changed();
    }

    private void turn(Press p, int to) {
        page = to;
        if (to == P_EMOJI) buildEmoji();
        p.key = nearest(p.x, p.y);
        ui.pageTurned();
    }

    void move(int id, float x, float y, long t) {
        Press p = find(id);
        if (p == null || p.done || (x == p.x && y == p.y)) return;
        p.x = x;
        p.y = y;
        if (p.options != null) {
            int cells = Math.round((x - p.openX) / unit);
            int pick = Math.max(0, Math.min(p.options.length - 1, p.key.side == 0 ? cells : -cells));
            if (pick != p.pick) {
                p.pick = pick;
                ui.changed();
            }
        } else if (p.code == SPACE) {
            slide(p, x, t);
        } else if (p.code == CHAR) {
            // A thumb rolls as it lifts, so a quick tap keeps the key it landed on.
            if (t - p.downAt < ROLL || p.key.near(x, y, unit * 0.3f)) return;
            Key k = nearest(x, y);
            if (k == null || k == p.key || k.code != CHAR || k.side != p.key.side) return;
            ui.fade(p.key, p.text());
            p.key = k;
            p.since = t;
            if (k.alts != null) ui.timer(p, t + HOLD_CHAR);
            else ui.cancelTimer(p);
            ui.changed();
        } else if (p.code == ENTER || p.code == EMOJI) {
            boolean in = p.key.near(x, y, unit * 0.6f);
            if (in != p.lit) {
                p.lit = in;
                ui.changed();
            }
        }
    }

    private void slide(Press p, float x, long t) {
        if (!p.sliding) {
            float far = Math.abs(x - p.x0);
            if (far < unit * (t - p.downAt < ROLL * 1.5f ? 0.8f : 0.4f)) return;
            p.sliding = true;
            p.slideX = x;
            return;
        }
        float step = unit * 0.25f;
        int n = (int) ((x - p.slideX) / step);
        if (n == 0) return;
        p.slideX += n * step;
        editor.moveCursor(n, p.steps == 0);
        p.steps++;
    }

    void up(int id, float x, float y, long t, boolean canceled) {
        Press p = find(id);
        if (p == null) return;
        if (canceled) {
            drop(p);
            return;
        }
        move(id, x, y, t);
        finish(p, t);
        if (p.lit) ui.fade(p.key, p.text());
        recycle(p);
        ui.changed();
    }

    private void recycle(Press p) {
        presses.remove(p);
        pool.add(p);
    }

    private void drop(Press p) {
        ui.cancelTimer(p);
        if (p.code == SHIFT) held = false;
        if (p.lit) ui.fade(p.key, p.text());
        recycle(p);
        ui.changed();
    }

    void timer(Press p, long now) {
        if (p.done) return;
        if (p.code == DEL) {
            editor.backspace();
            ui.timer(p, now + Math.max(25, 75 - 4 * p.repeats++));
        } else if (p.code == CHAR && p.key.alts != null) {
            p.options = p.upper ? p.key.upperAlts : p.key.alts;
            p.pick = 0;
            p.openX = p.x;
            float w = p.options.length * unit;
            float x = p.key.side == 0 ? p.key.cx() - unit / 2 : p.key.cx() + unit / 2 - w;
            p.popup = Math.max(0, Math.min(x, width - w));
        } else if (p.lit && (p.code == EMOJI || p.code == SYM)) {
            p.done = true;
            if (p.code == EMOJI) editor.pickKeyboard();
            else editor.openSettings();
        } else if (p.lit && p.code == ENTER) {
            p.done = true;
            enter(true);
        }
        ui.changed();
    }

    private void enter(boolean lineBreak) {
        editor.enter(lineBreak);
        manual = false;
        lastTap = 0;
        if (!held && shift == 1) shift = 0;
    }

    private void finish(Press p, long t) {
        ui.cancelTimer(p);
        if (p.done) return;
        p.done = true;
        // After a stall the timer can run before a release that really came earlier.
        if (p.options != null && t - p.since < HOLD_CHAR) p.options = null;
        switch (p.code) {
            case CHAR:
                editor.type(p.text());
                if (p.key.arg == 1) ui.remember(p.key.label);
                manual = false;
                lastTap = 0;
                if (!held && shift == 1) shift = 0;
                break;
            case SPACE:
                if (p.steps == 0) editor.type(" ");
                break;
            case SHIFT:
                held = false;
                if (used || shift == 2 || page != P_LETTERS) shift = 0;
                else if (lastTap != 0 && t - lastTap < DOUBLE_TAP) shift = 2;
                else shift = 1 - shift;
                manual = !used;
                lastTap = used ? 0 : t;
                break;
            case ENTER:
                // An automatic capital is not a shift the user asked for.
                if (p.lit) enter(page == P_LETTERS && (held || (shift == 1 && manual)));
                break;
            case EMOJI:
                if (p.lit) turn(p, P_EMOJI);
                p.lit = false;  // another key is under the thumb now
                break;
        }
    }
}
