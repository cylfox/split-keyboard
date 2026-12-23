package dev.splitkeyboard;

import java.util.HashMap;
import java.util.Map;

/** Run with: bash test/run.sh */
public final class KeysTest implements Keys.Editor, Keys.Ui {
    private final StringBuilder out = new StringBuilder();
    private final Map<Keys.Press, Long> timers = new HashMap<>();
    private final Keys keys = new Keys(this, this);
    private long now = 1000;

    private KeysTest() { keys.layout(1920, 100, 100, 0, 1370, 120); }

    public void type(String s) { out.append(s); }
    public void backspace() { out.append('<'); }
    public void enter(boolean lineBreak) { out.append(lineBreak ? "BR" : "\n"); }
    public void moveCursor(int steps, boolean first) { out.append(first ? "[" : "").append(steps).append(']'); }
    public void pickKeyboard() { out.append("PICK"); }
    public void openSettings() { out.append("SET"); }
    public void timer(Keys.Press p, long at) { timers.put(p, at); }
    public void cancelTimer(Keys.Press p) { timers.remove(p); }
    public void changed() {}
    public void pageTurned() {}
    public void fade(Keys.Key k, String text) {}
    public String[] emoji(int tab) { return tab == 0 ? new String[0] : new String[] {"A1", "B2"}; }
    public void remember(String e) { out.append('!'); }

    private Keys.Key key(String s) {
        for (Keys.Key k : keys.keys()) {
            if (k.label.equals(s) || (s.equals("shift") && k.code == Keys.SHIFT) || (s.equals("del") && k.code == Keys.DEL)
                    || (s.equals("space") && k.code == Keys.SPACE) || (s.equals("enter") && k.code == Keys.ENTER)
                    || (s.equals("emoji") && k.code == Keys.EMOJI)) return k;
        }
        throw new AssertionError("no key " + s);
    }

    private KeysTest wait(int ms) {
        long end = now + ms;
        while (true) {
            Keys.Press next = null;
            for (Keys.Press p : timers.keySet())
                if (timers.get(p) <= end && (next == null || timers.get(p) < timers.get(next))) next = p;
            if (next == null) break;
            now = timers.remove(next);
            keys.timer(next, now);
        }
        now = end;
        return this;
    }

    private KeysTest down(int id, String s) { keys.down(id, key(s).cx(), key(s).cy(), now); return this; }

    private Keys.Press press(int id) {
        for (Keys.Press p : keys.presses) if (p.id == id) return p;
        throw new AssertionError("no press " + id);
    }

    private KeysTest move(int id, float dx, float dy) {
        keys.move(id, press(id).x + dx, press(id).y + dy, now);
        return this;
    }

    private KeysTest up(int id) { keys.up(id, press(id).x, press(id).y, now, false); return this; }

    private KeysTest tap(String s) { return down(0, s).wait(60).up(0).wait(40); }

    private void is(String want) {
        if (!out.toString().equals(want)) throw new AssertionError("want " + want + " got " + out);
        if (!keys.presses.isEmpty() || !timers.isEmpty()) throw new AssertionError("left over after " + want);
    }

    private static KeysTest t() { return new KeysTest(); }

    public static void main(String[] a) {
        t().down(0, "h").wait(40).down(1, "e").wait(20).up(0).down(0, "l").up(1).up(0).is("hel");
        t().down(0, "h").down(1, "e").up(1).up(0).is("he");
        t().down(0, "a").down(1, "space").up(0).down(0, "b").up(1).up(0).is("a b");
        // Shift: tap, chord released in either order, lock, and a letter between two quick taps.
        t().tap("shift").tap("a").tap("b").is("Ab");
        t().down(0, "shift").down(1, "l").up(1).down(1, "o").up(1).up(0).tap("a").is("LOa");
        t().down(0, "shift").down(1, "l").up(0).up(1).tap("a").is("La");
        t().down(0, "l").down(1, "shift").up(0).up(1).tap("a").is("lA");
        t().tap("shift").tap("shift").tap("a").tap("b").tap("shift").tap("c").is("ABc");
        t().tap("shift").tap("a").tap("shift").tap("b").tap("c").is("ABc");
        // Automatic capitals: late answers, and the user's own choice wins.
        KeysTest k = t().down(0, "a");
        k.keys.autoShift(true);
        k.up(0).tap("b").is("Ab");
        k = t().tap("shift");
        k.keys.autoShift(false);
        k.tap("a").is("A");
        k = t();
        k.keys.autoShift(true);
        k.tap("shift");
        k.keys.autoShift(true);
        k.tap("a").is("a");
        // Accents, first one by default on both halves, and a stalled timer.
        t().down(0, "o").wait(320).up(0).is("ó");
        t().down(0, "a").wait(320).move(0, 100, 0).up(0).is("à");
        t().down(0, "o").wait(320).move(0, -100, 0).up(0).is("ò");
        t().tap("shift").down(0, "e").wait(320).up(0).is("É");
        k = t().down(0, "a").wait(320);
        k.keys.up(0, k.press(0).x, k.press(0).y, 1080, false);
        k.is("a");
        // Sliding: a slow slide corrects the letter, a roll while tapping does not.
        t().down(0, "g").wait(150).move(0, -90, 0).up(0).is("f");
        t().down(0, "g").wait(50).move(0, -90, 0).wait(80).up(0).is("g");
        // Space: a slide moves the cursor, a sloppy tap is still a space.
        t().down(0, "space").wait(200).move(0, 50, 0).move(0, 60, 0).move(0, -40, 0).up(0).is("[2]-1]");
        t().down(0, "space").wait(50).move(0, 60, 0).up(0).is(" ");
        // Delete repeats faster and faster, and typing stops it.
        t().tap("del").is("<");
        t().down(0, "del").wait(360).down(1, "b").wait(400).up(1).up(0).is("<<b");
        k = t().down(0, "del").wait(1350).up(0);
        if (k.out.length() < 22 || k.out.length() > 32) throw new AssertionError("deletes: " + k.out.length());
        // Pages turn on touch and the finger that turned them types nothing.
        t().down(0, "?123").down(1, "+").up(1).up(0).tap("ABC").tap("a").is("+a");
        t().down(0, "?123").wait(600).up(0).is("SET");
        t().down(0, "emoji").wait(600).up(0).is("PICK");
        t().tap("emoji").tap("A1").tap("ABC").tap("a").is("A1!a");
        // Cancel, enter slid off, and focus changes with a key down.
        k = t().down(0, "shift").down(1, "a");
        k.keys.cancelAll();
        k.tap("b").is("b");
        t().down(0, "enter").move(0, 0, -200).up(0).tap("enter").is("\n");
        // Enter: shift or a hold asks for a line break, an automatic capital does not.
        t().tap("shift").tap("enter").tap("a").is("BRa");
        t().down(0, "shift").down(1, "enter").up(1).up(0).tap("a").is("BRa");
        t().down(0, "enter").wait(600).up(0).is("BR");
        k = t();
        k.keys.autoShift(true);
        k.tap("enter").is("\n");
        k = t().down(0, "1").down(1, "9");
        k.keys.dropAllButLetters();
        k.keys.newField();
        k.up(1).up(0).is("19");
        k = t().down(0, "del");
        k.keys.newField();
        k.wait(900).is("<");
        System.out.println("ok");
    }
}
