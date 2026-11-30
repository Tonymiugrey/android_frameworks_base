package com.android.server.wm;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** Visual-only three-style contract. The caller resolves the per-user debug preference. */
enum R1RotationTheme {
    WHITE(
            new int[] {0xffffffff, 0xfff9f9f9},
            new int[] {0xffe0e3e7},
            0xff666666, 0xff747980, 0xffd7d9de, 0x290f1821, 1f),
    GRAY(
            new int[] {0xff585d69, 0xff555a65, 0xff4f545f, 0xff4a4e59, 0xff4e535e,
                    0xff555a65, 0xff585d69},
            null,
            0xfffafbff, 0xffffffff, 0xf2ffffff, 0x59101520, 1.2f),
    BLUE(
            new int[] {0xff7599ef, 0xff7095ee, 0xff6c92ed, 0xff6890ed, 0xff6c92ed,
                    0xff7296ee, 0xff7599ef},
            null,
            0xfffafbff, 0xffffffff, 0xf2ffffff, 0x59101520, 1.2f);

    private static final int[] DARK_TRACK = {0xff30343d, 0xff323640, 0xff343842,
            0xff373b45, 0xff393d47, 0xff3d414b, 0xff3a3e48};
    private final int[] fill;
    private final int[] track;
    final int label;
    final int glyph;
    private final int outline;
    private final int shadow;
    private final float outlineDp;

    R1RotationTheme(int[] fill, int[] track, int label, int glyph, int outline, int shadow,
            float outlineDp) {
        this.fill = fill;
        this.track = track;
        this.label = label;
        this.glyph = glyph;
        this.outline = outline;
        this.shadow = shadow;
        this.outlineDp = outlineDp;
    }

    static R1RotationTheme fromDebugValue(String value) {
        if (value == null) return WHITE;
        return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "gray" -> GRAY;
            case "blue" -> BLUE;
            default -> WHITE;
        };
    }

    static float fraction(float value) {
        return Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 0f;
    }

    /** Only paints; caller keeps its clock, coordinate transform, exact touch bounds and policy. */
    static final class Painter {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path capsule = new Path();
        private final RectF cached = new RectF();
        private R1RotationTheme cachedTheme;
        private Shader fillShader, trackShader;

        void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        private void prepare(R1RotationTheme theme, RectF bounds) {
            if (theme == cachedTheme && cached.equals(bounds)) return;
            cachedTheme = theme;
            cached.set(bounds);
            final float radius = bounds.height() / 2f;
            capsule.rewind();
            capsule.addRoundRect(bounds, radius, radius, Path.Direction.CW);
            final int[] trackColors = theme.track == null ? DARK_TRACK : theme.track;
            fillShader = new LinearGradient(0, bounds.top, 0, bounds.bottom,
                    theme.fill, null, Shader.TileMode.CLAMP);
            trackShader = trackColors.length <= 1 ? null : new LinearGradient(0, bounds.top, 0,
                    bounds.bottom, trackColors, null, Shader.TileMode.CLAMP);
        }

        void draw(Canvas canvas, R1RotationTheme theme, RectF bounds, float fraction,
                float density, int alpha) {
            if (!(bounds.height() > 0f) || bounds.width() < bounds.height() || alpha <= 0) return;
            prepare(theme, bounds);
            final float level = R1RotationTheme.fraction(fraction);
            final float radius = bounds.height() / 2f;
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            // Android's software Canvas honors the same soft shadow in every visual orientation.
            paint.setColor(0xffffffff);
            paint.setAlpha(alpha);
            final int shadowAlpha = Math.round((theme.shadow >>> 24) * (alpha / 255f));
            paint.setShadowLayer(3.25f * density, 0f, 1.4f * density,
                    (theme.shadow & 0x00ffffff) | (shadowAlpha << 24));
            final int[] trackColors = theme.track == null ? DARK_TRACK : theme.track;
            if (level >= 1f) {
                paint.setShader(fillShader);
            } else if (trackShader != null) {
                paint.setShader(trackShader);
            } else {
                paint.setColor(trackColors[0]);
                paint.setAlpha(alpha);
            }
            canvas.drawRoundRect(bounds, radius, radius, paint);
            paint.clearShadowLayer();

            if (level > 0f && level < 1f) {
                // One rounded outside clip; the moving edge INSIDE stays perfectly straight.
                final int restore = canvas.save();
                canvas.clipPath(capsule);
                paint.setShader(fillShader);
                paint.setColor(0xffffffff);
                paint.setAlpha(alpha);
                canvas.drawRect(bounds.left, bounds.top, bounds.left + level * bounds.width(),
                        bounds.bottom, paint);
                canvas.restoreToCount(restore);
            }

            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(density * theme.outlineDp);
            paint.setColor(theme.outline);
            paint.setAlpha(Math.round((theme.outline >>> 24) * (alpha / 255f)));
            canvas.drawRoundRect(bounds, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
