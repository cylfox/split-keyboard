package dev.splitkeyboard;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Line icons on a 24 x 24 grid. */
final class Icons {
    static final int SHIFT = 0, SHIFT_ON = 1, SHIFT_LOCK = 2, DELETE = 3, RETURN = 4, EMOJI = 5, SPACE = 6, SEARCH = 7,
            GO = 8, SEND = 9, NEXT = 10, PREVIOUS = 11, DONE = 12, LEFT = 13, RIGHT = 14;
    private static final float LINE = 1.9f;

    private static final Path[] PATHS = {
        lines("12 4 4 12 8.5 12 8.5 19 15.5 19 15.5 12 20 12 z"),
        lines("12 4 4 12 8.5 12 8.5 19 15.5 19 15.5 12 20 12 z"),
        lines("12 3 4.5 10.5 8.5 10.5 8.5 15.5 15.5 15.5 15.5 10.5 19.5 10.5 z 8.5 20 15.5 20"),
        lines("8.5 5.5 20.5 5.5 20.5 18.5 8.5 18.5 3 12 z 11.5 9.5 16.5 14.5 m 16.5 9.5 11.5 14.5"),
        lines("19.5 6 19.5 12.5 5 12.5 m 9.5 8 5 12.5 9.5 17"),
        lines("9 9.6 9 10.2 m 15 9.6 15 10.2"),
        lines("4.5 10 4.5 14.5 19.5 14.5 19.5 10"),
        lines("15 15 20 20"),
        lines("4.5 12 19 12 m 12.5 5.5 19 12 12.5 18.5"),
        lines("4 5 20.5 12 4 19 6.5 12 z 6.5 12 12 12"),
        lines("3.5 12 15.5 12 m 10 6.5 15.5 12 10 17.5 m 20 6 20 18"),
        lines("20.5 12 8.5 12 m 14 6.5 8.5 12 14 17.5 m 4 6 4 18"),
        lines("5 12.5 10 17.5 19.5 7"),
        lines("14.5 5.5 8 12 14.5 18.5"),
        lines("9.5 5.5 16 12 9.5 18.5"),
    };

    static {
        PATHS[EMOJI].addCircle(12, 12, 8.5f, Path.Direction.CW);
        PATHS[EMOJI].moveTo(8, 14);
        PATHS[EMOJI].quadTo(12, 18.5f, 16, 14);
        PATHS[SEARCH].addCircle(10.5f, 10.5f, 6, Path.Direction.CW);
    }

    /** "z" closes the line and "m" ends it; the next point starts another. */
    private static Path lines(String s) {
        Path p = new Path();
        String[] t = s.split(" ");
        boolean start = true;
        for (int i = 0; i < t.length; i++) {
            if (t[i].equals("z") || t[i].equals("m")) {
                if (t[i].equals("z")) p.close();
                start = true;
                continue;
            }
            float x = Float.parseFloat(t[i]), y = Float.parseFloat(t[++i]);
            if (start) p.moveTo(x, y);
            else p.lineTo(x, y);
            start = false;
        }
        return p;
    }

    static void draw(Canvas c, int icon, float cx, float cy, float size, Paint paint, int color, int halo) {
        c.save();
        c.translate(cx - size / 2, cy - size / 2);
        c.scale(size / 24, size / 24);
        paint.setStyle(Paint.Style.STROKE);
        if (halo != 0) {
            paint.setStrokeWidth(LINE + 2.4f);
            paint.setColor(halo);
            c.drawPath(PATHS[icon], paint);
        }
        paint.setStrokeWidth(LINE);
        paint.setStyle(icon == SHIFT_ON || icon == SHIFT_LOCK ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        paint.setColor(color);
        c.drawPath(PATHS[icon], paint);
        c.restore();
    }
}
