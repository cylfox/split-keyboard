package dev.splitkeyboard;

import android.content.Intent;
import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

public class SplitIme extends InputMethodService {
    private KeyboardView view;

    @Override public View onCreateInputView() {
        Window w = getWindow().getWindow();
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.setNavigationBarContrastEnforced(false);
        view = new KeyboardView(this);
        return view;
    }

    // Landscape would otherwise replace the app with a full-screen text box.
    @Override public boolean onEvaluateFullscreenMode() { return false; }

    // The built-in gamepad can count as a hardware keyboard, which would keep this one hidden.
    @Override public boolean onEvaluateInputViewShown() {
        super.onEvaluateInputViewShown();
        return true;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (view != null) view.start(restarting);
        updateAutoCap();
    }

    @Override public void onFinishInputView(boolean finishing) {
        super.onFinishInputView(finishing);
        if (view != null) view.cancelAll();
    }

    @Override public void onUpdateSelection(int a, int b, int c, int d, int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        updateAutoCap();
    }

    @Override public void onComputeInsets(Insets out) {
        super.onComputeInsets(out);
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

    private void updateAutoCap() {
        if (view == null || !Prefs.get(this).getBoolean(Prefs.AUTOCAP, false)) return;
        InputConnection ic = getCurrentInputConnection();
        EditorInfo info = getCurrentInputEditorInfo();
        if (ic == null || info == null || info.inputType == InputType.TYPE_NULL) return;
        view.autoShift(ic.getCursorCapsMode(info.inputType) != 0);
    }

    void type(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(s, 1);
    }

    void backspace() { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); }

    void enter() {
        if (!sendDefaultEditorAction(true)) sendKeyChar('\n');
    }

    void moveCursor(int dir) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ExtractedText t = ic.getExtractedText(new ExtractedTextRequest(), 0);
        if (t == null || t.text == null || t.selectionStart < 0) {
            sendDownUpKeyEvents(dir < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
            return;
        }
        int n = t.text.length();
        int pos = dir < 0 ? Math.min(t.selectionStart, t.selectionEnd) : Math.max(t.selectionStart, t.selectionEnd);
        if (t.selectionStart == t.selectionEnd) {
            if (dir < 0 && pos > 0) pos = Character.offsetByCodePoints(t.text, Math.min(pos, n), -1);
            else if (dir > 0 && pos < n) pos = Character.offsetByCodePoints(t.text, pos, 1);
            else return;
        }
        ic.setSelection(t.startOffset + pos, t.startOffset + pos);
    }

    void pickKeyboard() { getSystemService(InputMethodManager.class).showInputMethodPicker(); }

    void openSettings() {
        requestHideSelf(0);
        startActivity(new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
