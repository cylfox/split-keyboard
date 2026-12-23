package dev.splitkeyboard;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** A short click per key, sent from its own thread so the system call never delays a letter. */
final class Haptics {
    private static final VibrationEffect CLICK = VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
    private static Handler thread;

    private final Vibrator vibrator;
    private final Runnable click = this::click;

    Haptics(Context c) {
        vibrator = c.getSystemService(Vibrator.class);
        if (thread == null) {
            HandlerThread t = new HandlerThread("haptics", android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);
            t.start();
            thread = new Handler(t.getLooper());
        }
    }

    void press() { thread.post(click); }

    private void click() {
        // Touch usage is dropped when the system's touch vibration is off, as on the Retroid; the app has its own switch.
        if (Build.VERSION.SDK_INT >= 33)
            vibrator.vibrate(CLICK, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_PHYSICAL_EMULATION));
        else vibrator.vibrate(CLICK);
    }
}
