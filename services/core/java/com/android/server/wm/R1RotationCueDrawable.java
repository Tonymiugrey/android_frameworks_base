package com.android.server.wm;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** Passive drawing-only prototype for the focused app's own ViewOverlay; admits no input. */
public final class R1RotationCueDrawable extends Drawable {
    private static final float CUE_TEXT_SP = 16f;
    private static final float CUE_HEIGHT_DP = 38f;
    private static final float ICON_GUTTER_DP = 39f;
    private static final float END_PADDING_DP = 15f;
    private static final float EDGE_MARGIN_DP = 9f;
    /** Slide far enough to move the complete rim and soft shadow off the anchored strip. */
    static float edgeTravel(float density) {
        return (CUE_HEIGHT_DP + EDGE_MARGIN_DP + 6f) * density;
    }
    private static final String SUGGESTION = "双指搓动，即可旋转";
    private static final String RETURN = "反向搓动，转回原方向";
    private final float dp, sp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();
    private final R1RotationApprovedPainter mApprovedPainter = new R1RotationApprovedPainter();
    private R1RotationTheme mTheme = R1RotationTheme.WHITE;
    private R1GestureRotationGate.Cue cue;
    private R1GestureRotationGate.VisualPose pose;
    private int alpha = 255;

    public R1RotationCueDrawable(float density, float fontScale) {
        this.dp = density;
        this.sp = density * fontScale;
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, 650, false));
    }

    /** The trusted caller supplies the current user/cue's resolved debug style, never Settings. */
    void setTheme(R1RotationTheme theme) {
        final R1RotationTheme next = theme == null ? R1RotationTheme.WHITE : theme;
        if (mTheme != next) {
            mTheme = next;
            invalidateSelf();
        }
    }

    /** Call on the window UI thread with only fresh decisions for this exact focused root. */
    public void setCue(R1GestureRotationGate.Cue next,
            R1GestureRotationGate.VisualPose nextPose, Rect safeBounds) {
        cue = next;
        pose = nextPose;
        setBounds(safeBounds);
        invalidateSelf();
    }

    @Override public void draw(Canvas canvas) { drawTracked(canvas); }

    /** The exact geometry submitted with these pixels; null means no visible capsule was drawn. */
    R1CueSwipe.Area drawTracked(Canvas canvas) {
        return drawTracked(canvas, R1CueSwipe.Offset.ZERO, SystemClock.elapsedRealtime());
    }

    /** Offset is in current display pixels; the renderer clip and authority are unchanged. */
    R1CueSwipe.Area drawTracked(Canvas canvas, R1CueSwipe.Offset offset, long appearanceTime) {
        final var showing = cue;
        final long now = appearanceTime;
        if (showing == null || pose == null || alpha <= 0
                || now >= showing.deadline() || now < showing.start()) return null;
        Rect b = getBounds(); // current visible decor coordinates, already inset for cutout/bars
        boolean side = pose.edge() == R1GestureRotationGate.Edge.LEFT
                || pose.edge() == R1GestureRotationGate.Edge.RIGHT;
        float along = side ? b.height() : b.width();
        float across = side ? b.width() : b.height();
        if (along < 136 * dp || across < 58 * dp) return null;
        boolean undo = showing.type() == R1GestureRotationGate.Type.RETURN;
        String text = undo ? RETURN : SUGGESTION;
        paint.setTextSize(CUE_TEXT_SP * sp);
        // The three-second state changes the caption, not the anchored capsule's size.
        float content = ICON_GUTTER_DP * dp + Math.max(paint.measureText(SUGGESTION),
                paint.measureText(RETURN)) + END_PADDING_DP * dp;
        float w = Math.min(along - 16 * dp, content);
        float h = CUE_HEIGHT_DP * dp;
        float margin = EDGE_MARGIN_DP * dp + h / 2;
        float x = b.exactCenterX(), y = b.exactCenterY();
        switch (pose.edge()) {
            case TOP: y = b.top + margin; break;
            case RIGHT: x = b.right - margin; break;
            case BOTTOM: y = b.bottom - margin; break;
            case LEFT: x = b.left + margin; break;
        }

        final int restore = canvas.save();
        canvas.translate(x + offset.x(), y + offset.y());
        canvas.rotate(pose.angle());
        pill.set(-w / 2, -h / 2, w / 2, h / 2);
        // During a caller-provided fade the pill/track overlap, text and glyph should share
        // one alpha, not become darker or more opaque where multiple paints intersect.
        final int fade = alpha < 255 ? canvas.saveLayerAlpha(null, alpha) : -1;

        final R1RotationTheme theme = mTheme;
        // The visual countdown samples the exact same logical deadline as acceptance.
        final float level = undo ? (float) showing.remainingFraction(now) : 1f;
        final var glyphPose = R1RotationGlyph.Pose.from(showing.currentRotation(),
                showing.targetRotation(), R1GestureRotationGate.deltaAngle(
                        showing.currentRotation(), pose.gripRotation()));
        mApprovedPainter.draw(canvas, pill, theme, undo, level, glyphPose,
                now - showing.start(), text, dp, sp / dp);

        if (fade >= 0) canvas.restoreToCount(fade);
        canvas.restoreToCount(restore);
        return new R1CueSwipe.Area(x, y, w, h, pose.angle(), dp);
    }

    @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        mApprovedPainter.setColorFilter(filter);
        invalidateSelf();
    }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
