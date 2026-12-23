package dev.splitkeyboard;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import java.text.BreakIterator;

public class SplitIme extends InputMethodService implements Keys.Editor {
    private KeyboardView view;
    private final Runnable askCaps = this::updateAutoCap;
    private boolean typedLetter;

    // The field's text while a thumb slides on space, so a step does not have to wait for the app.
    private BreakIterator around;
    private int aroundStart, aroundLength, pos, mark;

    @Override public void onCreate() {
        super.onCreate();
        Emoji.warm();
    }

    @Override public View onCreateInputView() {
        Window w = getWindow().getWindow();
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.setNavigationBarContrastEnforced(false);
        w.setWindowAnimations(0);
        w.setDecorFitsSystemWindows(false);
        view = new KeyboardView(this);
        return view;
    }

    // Landscape would otherwise replace the app with a full-screen text box.
    @Override public boolean onEvaluateFullscreenMode() { return false; }

    // The Retroid firmware goes full screen in landscape without asking onEvaluateFullscreenMode.
    @Override public void updateFullscreenMode() {
        Configuration now = getResources().getConfiguration();
        int real = now.orientation;
        now.orientation = Configuration.ORIENTATION_PORTRAIT;
        try {
            super.updateFullscreenMode();
        } finally {
            now.orientation = real;
        }
    }

    // The built-in gamepad can count as a hardware keyboard, which would keep this one hidden.
    @Override public boolean onEvaluateInputViewShown() {
        super.onEvaluateInputViewShown();
        return true;
    }

    // An automatic (implicit) request is refused by default when the gamepad counts as a keyboard.
    @Override public boolean onShowInputRequested(int flags, boolean configChange) { return true; }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (view == null) return;
        hideSystemButtons();
        typedLetter = false;
        view.start(restarting, enterIcon(info));
        updateAutoCap();
    }

    @Override public void onFinishInputView(boolean finishing) {
        super.onFinishInputView(finishing);
        if (view == null) return;
        view.removeCallbacks(askCaps);
        // finishing is also true when the focus only moves on to the next field.
        if (finishing) view.keys().dropAllButLetters();
        else view.keys().cancelAll();
    }

    @Override public void onWindowHidden() {
        super.onWindowHidden();
        if (view != null) view.keys().cancelAll();
    }

    @Override public void onUpdateSelection(int oldStart, int oldEnd, int start, int end, int from, int to) {
        super.onUpdateSelection(oldStart, oldEnd, start, end, from, to);
        if (view == null) return;
        // getCursorCapsMode waits for the app, so skip it when a letter was just typed.
        if (typedLetter && oldStart == oldEnd && start == end && start > oldStart && start - oldStart <= 3) return;
        view.removeCallbacks(askCaps);
        view.post(askCaps);
    }

    @Override public void onComputeInsets(Insets out) {
        super.onComputeInsets(out);
        hideSystemButtons();
        if (view == null || !view.isShown()) return;
        int[] at = new int[2];
        view.getLocationInWindow(at);
        boolean lift = Prefs.get(this).getBoolean(Prefs.LIFT, false);
        int top = lift ? at[1] + view.keysTop() : getWindow().getWindow().getDecorView().getHeight();
        out.contentTopInsets = top;
        out.visibleTopInsets = top;
        out.touchableInsets = Insets.TOUCHABLE_INSETS_REGION;
        view.touchRegion(out.touchableRegion);
        out.touchableRegion.translate(at[0], at[1]);
    }

    // Android draws its hide and switch-keyboard buttons over the bottom row and has no setting for it before 15.
    private void hideSystemButtons() {
        if (!KeyboardView.gestures(this)) return;
        ViewGroup decor = (ViewGroup) getWindow().getWindow().getDecorView();
        for (int i = 0; i < decor.getChildCount(); i++) {
            View v = decor.getChildAt(i);
            if (v.getVisibility() != View.GONE && v.getClass().getName().endsWith(".NavigationBarFrame"))
                v.setVisibility(View.GONE);
        }
    }

    private void updateAutoCap() {
        if (view == null || !Prefs.get(this).getBoolean(Prefs.AUTOCAP, false)) return;
        InputConnection ic = getCurrentInputConnection();
        int modes = capsModes();
        view.keys().autoShift(ic != null && modes != 0 && ic.getCursorCapsMode(modes) != 0);
    }

    private int capsModes() {
        EditorInfo info = getCurrentInputEditorInfo();
        if (info == null || (info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return 0;
        return info.inputType & (InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_CAP_WORDS
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
    }

    @Override public void type(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(s, 1);
        typedLetter = Character.isLetter(s.charAt(0)) && (capsModes() & InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS) == 0;
    }

    @Override public void backspace() {
        typedLetter = false;
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
    }

    private static int action(EditorInfo info) {
        if (info == null || (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return EditorInfo.IME_ACTION_NONE;
        int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
        return action == EditorInfo.IME_ACTION_UNSPECIFIED ? EditorInfo.IME_ACTION_NONE : action;
    }

    private static int enterIcon(EditorInfo info) {
        switch (action(info)) {
            case EditorInfo.IME_ACTION_SEARCH: return Icons.SEARCH;
            case EditorInfo.IME_ACTION_GO: return Icons.GO;
            case EditorInfo.IME_ACTION_SEND: return Icons.SEND;
            case EditorInfo.IME_ACTION_NEXT: return Icons.NEXT;
            case EditorInfo.IME_ACTION_PREVIOUS: return Icons.PREVIOUS;
            case EditorInfo.IME_ACTION_DONE: return Icons.DONE;
            default: return Icons.RETURN;
        }
    }

    private static boolean multiLine(EditorInfo info) {
        return info != null && (info.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
                && (info.inputType & (InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE)) != 0;
    }

    @Override public void enter(boolean lineBreak) {
        typedLetter = false;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        EditorInfo info = getCurrentInputEditorInfo();
        int action = action(info);
        if (action != EditorInfo.IME_ACTION_NONE) {
            // Shift+Enter is the line break that web chats understand as well.
            if (lineBreak && multiLine(info)) shiftEnter(ic);
            else ic.performEditorAction(action);
        } else if (multiLine(info)) {
            // Chat apps can treat an Enter key event as send, but typed text is always a line break.
            if (lineBreak) shiftEnter(ic);
            else ic.commitText("\n", 1);
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        }
    }

    private static void shiftEnter(InputConnection ic) {
        long now = SystemClock.uptimeMillis();
        for (int act : new int[] {KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
            ic.sendKeyEvent(new KeyEvent(now, now, act, KeyEvent.KEYCODE_ENTER, 0,
                    KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                    KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    }

    @Override public void moveCursor(int steps, boolean first) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        typedLetter = false;
        if (first) readText(ic);
        if (around == null) {
            for (int i = Math.abs(steps); i > 0; i--)
                sendDownUpKeyEvents(steps < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
            return;
        }
        int dir = steps < 0 ? -1 : 1, n = Math.abs(steps), old = pos;
        boolean moved = pos != mark;
        if (moved) {
            pos = dir < 0 ? Math.min(pos, mark) : Math.max(pos, mark);
            n--;
        }
        for (; n > 0 && (dir < 0 ? pos > 0 : pos < aroundLength); n--)
            pos = dir < 0 ? around.preceding(pos) : around.following(pos);
        mark = pos;
        if (moved || pos != old) ic.setSelection(aroundStart + pos, aroundStart + pos);
        // Some apps hand over only the text near the cursor.
        if (n > 0 && pos != old) readText(ic);
    }

    private void readText(InputConnection ic) {
        ExtractedText t = ic.getExtractedText(new ExtractedTextRequest(), 0);
        around = null;
        if (t == null || t.text == null || t.selectionStart < 0 || t.selectionEnd < 0) return;
        around = BreakIterator.getCharacterInstance();
        around.setText(t.text.toString());
        aroundLength = t.text.length();
        aroundStart = t.startOffset;
        pos = Math.min(t.selectionEnd, aroundLength);
        mark = Math.min(t.selectionStart, aroundLength);
    }

    @Override public void pickKeyboard() { getSystemService(InputMethodManager.class).showInputMethodPicker(); }

    @Override public void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        requestHideSelf(0);
    }
}
