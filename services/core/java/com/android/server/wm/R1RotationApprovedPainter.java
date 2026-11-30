package com.android.server.wm;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.ColorFilter;

/** Pixel-only renderer extracted from the approved Android Canvas capsule source. */
final class R1RotationApprovedPainter {
    private static final int WHITE = 0, GRAY = 1, BLUE = 2;
    private static final long GESTURE_PERIOD_MS = 2000;
    private static final float[] STOPS = {0f, .14f, .31f, .51f, .68f, .88f, 1f};
    private static final int[] DARK_GRAY = {
        0xff585d69, 0xff555a65, 0xff4f545f, 0xff4a4e59, 0xff4e535e, 0xff555a65, 0xff585d69
    };
    private static final int[] LIGHT_BLUE = {
        0xff7599ef, 0xff7095ee, 0xff6c92ed, 0xff6890ed, 0xff6c92ed, 0xff7296ee, 0xff7599ef
    };
    private static final int[] EMPTY_WELL = {
        0xff30343d, 0xff323640, 0xff343842, 0xff373b45, 0xff393d47, 0xff3d414b, 0xff3a3e48
    };
    private static final int[] SHELL_WHITE = {0xffffffff, 0xfff9f9f9};
    private static final float[][] CLOCKWISE_VERTICAL = {{-12, 8, 0, -14, 1}, {12, -8, 0, 14, 0}};
    private static final float[][] REVERSE_VERTICAL = {{-12, -8, 0, 14, 1}, {12, 8, 0, -14, 0}};
    private static final float[][] CLOCKWISE_HORIZONTAL = {{-5, -14, 18, 0, 1}, {5, 14, -18, 0, 0}};
    private static final float[][] REVERSE_HORIZONTAL = {{5, -14, -18, 0, 0}, {-5, 14, 18, 0, 1}};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect glyphs = new Rect();
    private Canvas c;

    void setColorFilter(ColorFilter filter) { p.setColorFilter(filter); }

    void draw(Canvas canvas, RectF bounds, R1RotationTheme theme, boolean returning,
            float remaining, R1RotationGlyph.Pose pose, long elapsed, String text,
            float density, float fontScale) {
        final Gesture sample = Gesture.at(elapsed);
        c = canvas;
        final int save = canvas.save();
        // Respect the existing 6dp tail budget so no shadow lingers after edge exit.
        final float tail = 6f * density;
        canvas.clipRect(bounds.left - tail, bounds.top - tail,
                bounds.right + tail, bounds.bottom + tail);
        try {
            capsule(bounds, theme == R1RotationTheme.BLUE ? BLUE
                    : theme == R1RotationTheme.GRAY ? GRAY : WHITE,
                    returning, clamp(remaining), !pose.vertical(), pose.upperSign() > 0,
                    pose.upperSign() != 0, sample, text, fontScale);
        } finally {
            canvas.restoreToCount(save);
            c = null;
        }
    }
    private record Gesture(float progress, float handAlpha, float dotAlpha) {
        static Gesture at(long elapsed) {
            final float cycle = Math.floorMod(elapsed, GESTURE_PERIOD_MS)
                    / (float) GESTURE_PERIOD_MS;
            final float moving = ease((cycle - .17f) / .52f);
            final float hands = cycle > .76f ? 1 - ease((cycle - .76f) / .20f) : 1;
            return new Gesture(moving, hands, 1 - moving);
        }
    }
    private static float clamp(float p) { return Math.max(0, Math.min(1, p)); }
    private static float ease(float p) { p = clamp(p); return p * p * (3 - 2 * p); }

        void capsule(RectF bounds, int style, boolean returning, float remaining,
                     boolean upright, boolean clockwise, boolean drawGlyph, Gesture pose,
                     String text, float fontScale) {
            final boolean white = style == WHITE;
            final float w = returning ? 248 : 260;
            final RectF shape = box(-w / 2, -24, w, 48);
            c.save();
            c.translate(bounds.centerX(), bounds.centerY());
            c.scale(bounds.width() / w, bounds.height() / 48f);
            final Path outline = roundPath(shape, 24);

            if (white) {
                for (int i = 0; i < 3; i++) {
                    final float padding = 9 - i * 3;
                    final float shadow = i == 0 ? .023f : i == 1 ? .031f : .058f;
                    rounded(box(shape.left - padding * .44f, shape.top - padding * .12f,
                            w + padding * .88f, 48 + padding * 1.04f), 24 + padding * .44f,
                            argb(0xff000000, shadow));
                }
                gradient(outline, shape.centerX(), shape.top, shape.centerX(), shape.bottom,
                        SHELL_WHITE, null);
                if (returning && remaining < 1) {
                    c.save();
                    c.clipPath(outline);
                    rect(box(shape.left + w * remaining, shape.top,
                            w * (1 - remaining), 48), 0xffe0e3e7);
                    c.restore();
                }
            } else {
                final float rim = 2.15f;
                final RectF i = new RectF(shape);
                i.inset(rim, rim);
                final Path inside = roundPath(i, 24 - rim);
                p.setColor(0xfffafafa);
                p.setShadowLayer(8.2f, 0, 4.7f, 0x6b0c0e15);
                c.drawPath(outline, p);
                p.clearShadowLayer();
                c.save();
                c.clipPath(inside);
                final int[] material = style == GRAY ? DARK_GRAY : LIGHT_BLUE;
                if (returning) {
                    gradient(inside, 0, i.top, 0, i.bottom, EMPTY_WELL, STOPS);
                    if (remaining > 0) {
                        c.save();
                        if (remaining < 1) c.clipRect(i.left, i.top, i.left + i.width() * remaining, i.bottom);
                        gradient(inside, 0, i.top, 0, i.bottom, material, STOPS);
                        c.restore();
                    }
                } else {
                    gradient(inside, 0, i.top, 0, i.bottom, material, STOPS);
                }
                stroke(inside, 0x47141822, 1.05f);
                c.restore();
            }

            c.save();
            c.clipPath(outline);
            if (drawGlyph) gesture(shape.left + (returning ? 36 : 49),
                    0, upright, clockwise, white, pose);
            c.restore();
            chipText(text, shape.left + (returning ? 153 : 164),
                    0, white ? 0xff666666 : 0xfff8f8f9, fontScale,
                    returning ? 160 : 156);
            c.restore();
        }

        void gesture(float x, float y, boolean upright, boolean clockwise, boolean light, Gesture m) {
            c.save();
            c.translate(x, y);
            final float scale = upright ? .61f : .78f;
            c.scale(scale, scale);
            // The physical grip picks the opposite movement axis. Never use app orientation.
            final float[][] vectors = upright ? clockwise ? CLOCKWISE_HORIZONTAL : REVERSE_HORIZONTAL
                    : clockwise ? CLOCKWISE_VERTICAL : REVERSE_VERTICAL;
            for (float[] v : vectors) arrow(v[0], v[1], v[2], v[3], m);
            for (float[] v : vectors) {
                float px = v[0] + v[2] * m.progress, py = v[1] + v[3] * m.progress;
                thumb(px, py, upright ? v[2] > 0 : v[4] == 1, light, m.handAlpha);
            }
            c.restore();
        }

        void arrow(float x, float y, float dx, float dy, Gesture m) {
            final float n = (float) Math.hypot(dx, dy), u = dx / n, v = dy / n;
            final float tx = x + dx, ty = y + dy;
            for (int k = 0; k < 10; k++) {
                final float q = k / 10f, e = (k + 1) / 10f;
                Path line = new Path();
                line.moveTo(x + q * dx, y + q * dy);
                line.lineTo(x + e * dx, y + e * dy);
                stroke(line, argb(0xff719fda, .26f + q * .62f), 2.05f);
            }
            Path arrow = new Path();
            arrow.moveTo(tx - u * 5 + v * 3.2f, ty - v * 5 - u * 3.2f);
            arrow.lineTo(tx, ty);
            arrow.lineTo(tx - u * 5 - v * 3.2f, ty - v * 5 + u * 3.2f);
            stroke(arrow, argb(0xff719fda, .91f), 2.1f);
            circle(x, y, 6, argb(0xffabc8ee, .39f * m.dotAlpha));
            final float tail = 1 - ease((m.progress - .37f) / .34f);
            if (m.progress > .035f && tail > 0) {
                circle(x + dx * m.progress, y + dy * m.progress, 4.6f, argb(0xffa4c2eb, .30f * tail));
            }
        }

        void thumb(float x, float y, boolean left, boolean light, float alpha) {
            Path q = new Path();
            if (left) {
                q.moveTo(-22, -4);
                q.cubicTo(-18,-5, -14,-8, -12,-9);
                q.cubicTo(-8,-10, -8,-5, -4,-5);
                q.cubicTo(1,-5, 4,-2.5f, 1.5f,0);
                q.cubicTo(-1,3.4f, -5.3f,3.6f, -10,3);
                q.cubicTo(-14,4, -15,10, -19,11);
                q.lineTo(-22,9);
            } else {
                q.moveTo(22,-4);
                q.cubicTo(18,-5.4f, 15,-9, 13,-9);
                q.cubicTo(9,-9, 7,-4.7f, 4,-4.4f);
                q.cubicTo(0,-4.4f, -4,-2.1f, -1.8f,.4f);
                q.cubicTo(.8f,3.2f, 7,3.1f, 10.7f,3.6f);
                q.cubicTo(14,4.1f, 16,10.1f, 19,11.4f);
                q.lineTo(22,8.8f);
            }
            q.close();
            c.save();
            c.translate(x, y);
            p.setColor(argb(light ? 0xff92969c : 0xfff9fafc, alpha));
            c.drawPath(q, p);
            stroke(q, argb(light ? 0xff747982 : 0xffe3e7ed, alpha), .78f);
            c.restore();
        }

        void chipText(String text, float x, float y, int color, float fontScale, float maxWidth) {
            font(17 * fontScale, 700);
            final float measured = p.measureText(text);
            if (measured > maxWidth) p.setTextSize(p.getTextSize() * maxWidth / measured);
            p.getTextBounds(text, 0, text.length(), glyphs);
            p.setColor(color);
            c.drawText(text, x - p.measureText(text) / 2, y - glyphs.exactCenterY(), p);
        }

        void font(float size, int weight) {
            p.setTypeface(Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), weight, false));
            p.setTextSize(size);
        }

        void gradient(Path shape, float x1, float y1, float x2, float y2, int[] stops, float[] loc) {
            p.setColor(0xffffffff);
            p.setShader(new LinearGradient(x1, y1, x2, y2, stops, loc, Shader.TileMode.CLAMP));
            c.drawPath(shape, p);
            p.setShader(null);
        }

        void rounded(RectF r, float radius, int color) {
            p.setColor(color);
            c.drawRoundRect(r, radius, radius, p);
        }

        void rect(RectF r, int color) { p.setColor(color); c.drawRect(r, p); }
        void circle(float x, float y, float r, int color) { p.setColor(color); c.drawCircle(x, y, r, p); }
        void stroke(Path path, int color, float width) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(color);
            p.setStrokeWidth(width);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }
    private static int argb(int rgb, float opacity) {
        return (rgb & 0x00ffffff) | (Math.round(clamp(opacity) * 255) << 24);
    }

    private static RectF box(float x, float y, float w, float h) { return new RectF(x, y, x + w, y + h); }

    private static Path roundPath(RectF r, float radius) {
        Path result = new Path();
        result.addRoundRect(r, radius, radius, Path.Direction.CW);
        return result;
    }
}

