package com.android.server.wm;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;

/** Drawn direction legend only. Its geometry never participates in motion recognition. */
final class R1RotationGlyph {
    private static final long PERIOD_MS = 950;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path thumb = new Path();

    R1RotationGlyph() {
        // Thumb seen from above. Rotate the lower thumb 180 degrees for an opposing hand.
        thumb.moveTo(-6.0f, 1.45f);
        thumb.cubicTo(-6.5f, 0f, -5.9f, -1.4f, -4.05f, -2.0f);
        thumb.cubicTo(-2.4f, -2.55f, -0.2f, -2.1f, 1.15f, -1.55f);
        thumb.cubicTo(2.4f, -1.1f, 3.7f, -1.5f, 4.5f, -1.05f);
        thumb.cubicTo(5.4f, -.55f, 5.65f, .1f, 5.65f, .65f);
        thumb.cubicTo(5.65f, 1.45f, 4.65f, 2.07f, 3.6f, 2.08f);
        thumb.lineTo(-3.6f, 2.55f);
        thumb.cubicTo(-4.75f, 2.65f, -5.7f, 2.16f, -6.0f, 1.45f);
        thumb.close();
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    record Pose(boolean vertical, int upperSign) {
        static Pose from(int current, int target, int alreadyAppliedCanvasAngle) {
            final int effectiveGrip = Math.floorMod(current + alreadyAppliedCanvasAngle / 90, 4);
            final int delta = Math.floorMod(target - current, 4);
            final int sign = delta == 1 ? 1 : delta == 3 ? -1 : 0;
            return new Pose((effectiveGrip & 1) != 0, sign);
        }
        int rawXForUpperArrow() { return vertical ? 0 : upperSign; }
        int rawYForUpperArrow() { return vertical ? upperSign : 0; }
    }

    void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }

    void draw(Canvas canvas, float centerX, float centerY, float density, Pose pose,
            int color, int alpha, long elapsed) {
        if (pose.upperSign == 0 || alpha <= 0) return;
        final int save = canvas.save();
        canvas.translate(centerX, centerY);
        canvas.scale(density, density);
        // Only the glyph is turned in the already-upright local capsule coordinate system.
        if (pose.vertical) canvas.rotate(90f);
        final int s = pose.upperSign;
        final float phase = Math.floorMod(elapsed, PERIOD_MS) / (float) PERIOD_MS;
        // Move only in the indicated direction; fade and reset without a visible reverse motion.
        final float move = 3.4f * smooth(Math.min(1f, phase / .58f));
        final float opacity = phase < .1f ? .57f + .43f * (phase / .1f)
                : phase <= .64f ? 1f : Math.max(0f, (.88f - phase) / .24f);
        paint.setColor(color);
        paint.setAlpha(Math.round(0.8f * alpha));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.0f);
        arrow(canvas, s, -8.1f);
        arrow(canvas, -s, 8.1f);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.round(alpha * opacity));
        // The path's tip is +X. Both tips must agree with their own arrow, for either turn.
        drawThumb(canvas, -1.7f * s + s * move, -3.8f, s < 0);
        drawThumb(canvas, 1.7f * s - s * move, 3.8f, s > 0);
        canvas.restoreToCount(save);
    }

    private void arrow(Canvas canvas, int s, float y) {
        final float tip = 8.7f * s;
        canvas.drawLine(-7.7f * s, y, tip, y, paint);
        canvas.drawLine(tip, y, tip - s * 2.6f, y - 1.8f, paint);
        canvas.drawLine(tip, y, tip - s * 2.6f, y + 1.8f, paint);
    }

    private void drawThumb(Canvas canvas, float x, float y, boolean opposite) {
        final int save = canvas.save();
        canvas.translate(x, y);
        if (opposite) canvas.rotate(180f);
        canvas.drawPath(thumb, paint);
        canvas.restoreToCount(save);
    }

    private static float smooth(float x) { return x * x * (3f - 2f * x); }
}
