package dev.splitkeyboard;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** A short pulse per key, sent from its own thread so the system call never delays a letter. */
final class Haptics {
    private static Handler thread;

    private final Vibrator vibrator;
    private final Runnable pulse = this::pulse;
    private volatile VibrationEffect effect;

    Haptics(Context c, int percent) {
        vibrator = c.getSystemService(Vibrator.class);
        if (thread == null) {
            HandlerThread t = new HandlerThread("haptics", android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);
            t.start();
            thread = new Handler(t.getLooper());
        }
        strength(percent);
    }

    /**
     * Measured with the Retroid Pocket 6 accelerometer: its motor ignores the scale of composed effects, but follows
     * pulse length. 30 ms equals EFFECT_CLICK and 20 ms is about half of it; under 10 ms only amplitude is left.
     */
    void strength(int percent) {
        if (percent <= 0) {
            effect = null;
            return;
        }
        int amplitude = percent >= 30 ? 255 : 25 + 230 * percent / 30;
        effect = VibrationEffect.createOneShot(10 + percent / 5, amplitude);
    }

    void press() { if (effect != null) thread.post(pulse); }

    private void pulse() {
        VibrationEffect e = effect;
        if (e == null) return;
        // Touch usage is dropped when the system's touch vibration is off, as on the Retroid; the app has its own slider.
        if (Build.VERSION.SDK_INT >= 33)
            vibrator.vibrate(e, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_PHYSICAL_EMULATION));
        else vibrator.vibrate(e);
    }
}
