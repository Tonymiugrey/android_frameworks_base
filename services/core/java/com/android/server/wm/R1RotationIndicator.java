package com.android.server.wm;

import android.graphics.BLASTBufferQueue;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Slog;
import android.view.DisplayInfo;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.WindowManagerPolicyConstants;
import com.android.server.wm.utils.CoordinateTransforms;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Draw-only cue. No window or input channel, including when tracking its actual presentation. */
final class R1RotationIndicator {
    private static final String TAG = "R1RotationIndicator";
    private static final String STYLE_SETTING = "r1_rotation_cue_style";
    private final DisplayContent mDisplay;
    private final Executor mHandler;
    private final Consumer<Visibility> mVisibility;
    // WMS never acquires a buffer queue or calls a visibility callback under this lock.
    private final Object mCaptureLayerLock = new Object();
    private SurfaceControl mLayer;
    private ForwardLayer mSubmitted;
    private ParkedLayer mParked;

    static final class ForwardLayer {
        final Layout layout;
        final SurfaceControl layer;
        final int left, top;
        volatile long until;
        volatile boolean retired;
        private boolean exitInFlight; // guarded by mCaptureLayerLock

        ForwardLayer(Layout layout, SurfaceControl layer, Rect strip) {
            this.layout = layout;
            this.layer = layer;
            left = strip.left;
            top = strip.top;
        }

        ForwardLayer(ForwardLayer prior) {
            layout=prior.layout; layer=prior.layer; left=prior.left; top=prior.top;
        }

        boolean live() {
            return !retired && SystemClock.elapsedRealtime() < until;
        }
    }

    private record ParkedLayer(ForwardLayer reference, BLASTBufferQueue buffers, Surface surface) {}

    SurfaceControl[] acquireLayersForRotationCapture() {
        synchronized (mCaptureLayerLock) {
            final var previous = mParked == null ? null : mParked.reference.layer;
            final boolean oldValid = previous != null && previous.isValid();
            final boolean currentValid = mLayer != null && mLayer.isValid();
            if (!oldValid && !currentValid) return null;
            final var layers = new SurfaceControl[(oldValid ? 1 : 0) + (currentValid ? 1 : 0)];
            if (oldValid) layers[0] = new SurfaceControl(previous, TAG + ":oldRotationCapture");
            if (currentValid) {
                layers[layers.length - 1] = new SurfaceControl(mLayer, TAG + ":rotationCapture");
            }
            return layers;
        }
    }

    ForwardLayer claimForward(Layout expected, long until) {
        synchronized (mCaptureLayerLock) {
            final var s = mSubmitted;
            if (s == null || !s.layout.same(expected) || !s.layer.isValid()
                    || s.until != 0 || s.retired) return null;
            s.until = until;
            return s;
        }
    }

    boolean transformForward(ForwardLayer s, DisplayInfo di, SurfaceControl.Transaction t) {
        synchronized (mCaptureLayerLock) {
            if (mSubmitted != s || !s.live() || !s.layer.isValid()
                    || di.displayId != s.layout.display || di.logicalDensityDpi != s.layout.density
                    || (di.rotation - s.layout.rotation + 4) % 2 != 1
                    || di.logicalHeight != s.layout.width || di.logicalWidth != s.layout.height) {
                return false;
            }
            // Follow the stock SeamlessRotator composition/position, with no crop, alpha,
            // input-handle, parent or layer-stack changes. In physical space nothing moves.
            try {
                final Matrix transform = new Matrix();
                CoordinateTransforms.transformToRotation(s.layout.rotation, di.rotation, di, transform);
                final float[] position = {s.left, s.top};
                transform.mapPoints(position);
                t.setMatrix(s.layer, transform, new float[9]);
                t.setPosition(s.layer, position[0], position[1]);
                return true;
            } catch (RuntimeException unavailable) {
                // A visual-only layer can never abort an authoritative display transaction.
                Slog.w(TAG, "Cannot carry rotation cue across projection", unavailable);
                return false;
            }
        }
    }

    private BLASTBufferQueue mBuffers;
    private Surface mSurface;
    private R1RotationCueDrawable mDrawable;
    private Frame mFrame;
    private boolean mRenderFailed;
    private R1GestureRotationGate.Cue mStyleCue;
    private int mStyleUser = -1;
    private R1RotationTheme mStyle = R1RotationTheme.fromDebugValue(null);

    record Layout(R1GestureRotationGate.Cue cue, R1GestureRotationGate.VisualPose pose,
            int display, int userId, int rotation, int width, int height, int density,
            int safeLeft, int safeTop, int safeRight, int safeBottom) {
        static Layout of(R1GestureRotationGate.Cue cue, DisplayInfo di,
                R1GestureRotationGate.VisualPose pose, int userId, Insets navigation) {
            if (cue == null || di == null || pose == null) return null;
            final Rect insets = di.displayCutout == null ? new Rect() : di.displayCutout.getSafeInsets();
            return new Layout(cue, pose, di.displayId, userId, di.rotation, di.logicalWidth, di.logicalHeight,
                    di.logicalDensityDpi, Math.max(insets.left, navigation.left),
                    Math.max(insets.top, navigation.top), Math.max(insets.right, navigation.right),
                    Math.max(insets.bottom, navigation.bottom));
        }
        boolean same(Layout other) {
            return other != null && cue == other.cue && equals(other);
        }
        Rect safe() {
            return new Rect(safeLeft, safeTop, width - safeRight, height - safeBottom);
        }
    }

    /** A unique continuous compositor-visible interval for the exact first buffer of this layout. */
    record Visibility(Layout layout, R1CueSwipe.Area area, long observedUptime, boolean visible, long ownerProof) {}

    private static final class Frame {
        final Layout layout;
        final Rect safe, strip;
        R1CueSwipe.Area area;
        boolean applied, committed, trusted, reported, needNeutral, hadCallback;
        int proof; long ownerProof;
        final ForwardLayer forward;
        Frame(Layout layout, Rect safe, Rect strip, ForwardLayer forward) {
            this.layout = layout;
            this.safe = safe;
            this.strip = strip;
            this.forward = forward;
        }
    }

    R1RotationIndicator(DisplayContent display, Executor handler, Consumer<Visibility> visibility) {
        mDisplay = display;
        mHandler = handler;
        mVisibility = visibility;
    }

    boolean render(Layout requested) {
        return render(requested, R1CueSwipe.Offset.ZERO, false, 0L, false, false);
    }

    /**
     * Repaint only inside the already trusted, static crop. A visual-only exit never allocates,
     * positions, reports, or transfers the authority of a presentation.
     */
    boolean render(Layout requested, R1CueSwipe.Offset offset, boolean departure,
            long departureAppearance, boolean freshNeutral) {
        return render(requested, offset, departure, departureAppearance, freshNeutral, false);
    }

    boolean render(Layout requested, R1CueSwipe.Offset offset, boolean departure,
            long departureAppearance, boolean freshNeutral, boolean entering) {
        return render(requested, offset, departure, departureAppearance, freshNeutral, entering, null);
    }

    boolean render(Layout requested, R1CueSwipe.Offset offset, boolean departure,
            long departureAppearance, boolean freshNeutral, boolean entering, ForwardLayer forward) {
        return render(requested, offset, departure, departureAppearance, freshNeutral, entering, forward, 0);
    }

    boolean render(Layout requested, R1CueSwipe.Offset offset, boolean departure,
            long departureAppearance, boolean freshNeutral, boolean entering, ForwardLayer forward,
            long ownerProof) {
        if (forward != null && !forward.live()) forward = null;
        if (forward == null) releaseParked(true);
        if (requested == null && forward != null) {
            if (mParked != null && mParked.reference == forward) {
                releaseCurrent();
                return false;
            }
            if (mSubmitted == forward) return false; // Freeze the actual submitted source buffer.
        }
        if (requested == null) {
            release();
            mRenderFailed = false;
            return false;
        }
        if (mRenderFailed) return false;
        try {
            if (departure && (mFrame == null || !mFrame.layout.same(requested)
                    || !mFrame.applied)) {
                release();
                return false;
            }
            if (mFrame == null || !mFrame.layout.same(requested)) {
                // A new layout gets a new layer and queue. Its first buffer cannot be confused
                // with in-flight animation frames at the old location or of an old cue.
                if (forward != null && requested.cue.type() == R1GestureRotationGate.Type.RETURN
                        && mSubmitted == forward) {
                    parkCurrent(forward);
                } else {
                    releaseCurrent();
                }
                final Rect safe = requested.safe();
                final float density = requested.density / 160f;
                final boolean side = requested.pose.edge() == R1GestureRotationGate.Edge.LEFT
                        || requested.pose.edge() == R1GestureRotationGate.Edge.RIGHT;
                if ((side ? safe.height() : safe.width()) < 136 * density
                        || (side ? safe.width() : safe.height()) < 58 * density) return false;
                final Rect strip = new Rect(safe);
                final int thickness = (int) Math.ceil(96 * density);
                switch (requested.pose.edge()) {
                    case TOP -> strip.bottom = Math.min(strip.bottom, strip.top + thickness);
                    case RIGHT -> strip.left = Math.max(strip.left, strip.right - thickness);
                    case BOTTOM -> strip.top = Math.max(strip.top, strip.bottom - thickness);
                    case LEFT -> strip.right = Math.min(strip.right, strip.left + thickness);
                }
                if (strip.width() <= 0 || strip.height() <= 0) return false;
                final SurfaceControl layer = mDisplay.makeOverlay().setName(TAG).setBLASTLayer()
                        .setFormat(PixelFormat.TRANSLUCENT).setHidden(true).setCallsite(TAG).build();
                synchronized (mCaptureLayerLock) { mLayer = layer; }
                mBuffers = new BLASTBufferQueue(TAG, mLayer, strip.width(), strip.height(),
                        PixelFormat.RGBA_8888);
                mSurface = mBuffers.createSurface();
                mDrawable = new R1RotationCueDrawable(density, 1f);
                mDrawable.setTheme(themeFor(requested));
                final Frame first = new Frame(requested, safe, strip,
                        mParked != null && mParked.reference == forward ? forward : null);
                first.ownerProof = ownerProof;
                mFrame = first;
                first.needNeutral = entering;
                if (!capture(first, offset, true, !entering, SystemClock.elapsedRealtime())) {
                    release();
                }
                return false;
            }
            final Frame current = mFrame;
            if (freshNeutral && !departure) {
                revoke(current);
                current.ownerProof = ownerProof;
                current.needNeutral = true;
            }
            if (!current.applied) return false;
            final long appearance = departure
                    ? departureAppearance : SystemClock.elapsedRealtime();
            if (!departure && !entering && current.needNeutral
                    && offset.x() == 0 && offset.y() == 0) {
                // Bind authorization to this actual neutral buffer on the same Surface.
                // Do not swap in a hidden/recreated layer at the end of entry or rebound.
                current.needNeutral = false;
                if (!capture(current, offset, false, true, appearance)) {
                    release();
                    return false;
                }
            } else {
                final Canvas canvas = mSurface.lockCanvas(null);
                try {
                    draw(current, canvas, offset, appearance);
                } finally {
                    mSurface.unlockCanvasAndPost(canvas);
                }
            }
            // The existing two-finger pathway needs a submitted cue, not an API-dependent
            // trusted-presentation callback. The new single-finger pathway requires both.
            return !entering || Math.abs(offset.x()) + Math.abs(offset.y())
                    < R1RotationCueDrawable.edgeTravel(requested.density / 160f) - 0.5f;
        } catch (RuntimeException failure) {
            mRenderFailed = true;
            Slog.w(TAG, "Rotation cue unavailable", failure);
            release();
            return false;
        }
    }

    /** Debug setting is read off the WM lock on the next cue, not on every frame. */
    private R1RotationTheme themeFor(Layout layout) {
        final var cue = layout.cue;
        if (layout.userId != mStyleUser || !cue.equals(mStyleCue)) {
            // A debug change is picked up by the next independent suggestion, not halfway
            // through the already displayed suggestion-to-return interaction.
            if (layout.userId == mStyleUser && mStyleCue != null
                    && cue.type() == R1GestureRotationGate.Type.RETURN
                    && mStyleCue.type() == R1GestureRotationGate.Type.SUGGESTION
                    && cue.currentRotation() == mStyleCue.targetRotation()
                    && cue.targetRotation() == mStyleCue.currentRotation()) {
                mStyleCue = cue;
                return mStyle;
            }
            mStyleUser = layout.userId;
            mStyleCue = cue;
            String value = null;
            try {
                value = Settings.Secure.getStringForUser(
                        mDisplay.mWmService.mContext.getContentResolver(), STYLE_SETTING,
                        layout.userId);
            } catch (RuntimeException unavailable) {
                Slog.w(TAG, "Cannot read rotation cue style; using default", unavailable);
            }
            mStyle = R1RotationTheme.fromDebugValue(value);
        }
        return mStyle;
    }

    private R1CueSwipe.Area draw(Frame frame, Canvas canvas,
            R1CueSwipe.Offset offset, long appearanceTime) {
        canvas.drawColor(0, PorterDuff.Mode.CLEAR);
        canvas.translate(-frame.strip.left, -frame.strip.top);
        mDrawable.setCue(frame.layout.cue, frame.layout.pose, frame.safe);
        return mDrawable.drawTracked(canvas, offset, appearanceTime);
    }

    private boolean capture(Frame frame, R1CueSwipe.Offset offset, boolean first,
            boolean authorize, long appearance) {
        final Canvas canvas = mSurface.lockCanvas(null);
        try {
            final R1CueSwipe.Area area = draw(frame, canvas, offset, appearance);
            if (area == null) return false;
            final int proof = authorize ? ++frame.proof : 0;
            if (authorize) {
                frame.area = area;
                frame.trusted = frame.committed = false;
            }
            if (!mBuffers.syncNextTransaction(transaction -> mHandler.execute(
                    () -> applyBuffer(frame, transaction, first, proof)))) {
                throw new IllegalStateException("Cannot bind rotation cue buffer");
            }
            return true;
        } finally {
            mSurface.unlockCanvasAndPost(canvas);
        }
    }

    private void revoke(Frame frame) {
        report(frame, true);
        frame.proof++;
        frame.committed = frame.trusted = false;
    }

    private void applyBuffer(Frame frame, SurfaceControl.Transaction transaction,
            boolean first, int proof) {
        try (transaction) {
            if (mFrame != frame || mLayer == null
                    || SystemClock.elapsedRealtime() >= frame.layout.cue.deadline()) return;
            if (first && frame.forward != null && !frame.forward.live()) {
                // Focus/lock/physical geometry/timeout changed before this submitted buffer.
                release();
                return;
            }
            final boolean replacingForward = first && frame.forward != null && mParked != null
                    && mParked.reference == frame.forward;
            if (replacingForward) {
                transaction.remove(mParked.reference.layer);
                transaction.addTransactionCommittedListener(mHandler,
                        () -> finishForwardReplacement(frame.forward));
            }
            if (first) {
                InputMonitor.setTrustedOverlayInputInfo(mLayer, transaction, frame.layout.display, TAG);
                // Same parent as the legacy opaque freeze screenshot. One layer higher
                // keeps this display-level overlay independent from app animation.
                transaction.setLayer(mLayer, WindowManagerPolicyConstants.SCREEN_FREEZE_LAYER_BASE + 1)
                        .setPosition(mLayer, frame.strip.left, frame.strip.top).show(mLayer);
            }
            if (proof != 0 && frame.proof == proof) {
                try {
                    if (frame.hadCallback) transaction.clearTrustedPresentationCallback(mLayer);
                    transaction.setTrustedPresentationCallback(mLayer,
                            new SurfaceControl.TrustedPresentationThresholds(1f, 1f, 1),
                            mHandler, trusted -> {
                                if (mFrame == frame && frame.proof == proof) {
                                    frame.trusted = trusted;
                                    report(frame, false);
                                }
                            });
                    frame.hadCallback = true;
                } catch (RuntimeException unavailable) {
                    Slog.w(TAG, "Trusted presentation unavailable; dismiss remains disabled", unavailable);
                }
                transaction.addTransactionCommittedListener(mHandler, () -> {
                    if (mFrame == frame && frame.proof == proof) {
                        frame.committed = true;
                        report(frame, false);
                    }
                });
            }
            // Concurrent WM invalidation and replacement have a single claim point. No
            // callback or WM lock acquisition occurs while holding the capture-layer lock.
            synchronized (mCaptureLayerLock) {
                if (replacingForward && !frame.forward.live()) return;
                transaction.apply();
                if (first) mSubmitted = new ForwardLayer(frame.layout, mLayer, frame.strip);
            }
            frame.applied = true;
        } catch (RuntimeException failure) {
            mRenderFailed = true;
            Slog.w(TAG, "Rotation cue buffer unavailable", failure);
            release();
        }
    }

    private void report(Frame frame, boolean forceHidden) {
        final boolean visible = !forceHidden && frame.committed && frame.trusted
                && SystemClock.elapsedRealtime() < frame.layout.cue.deadline();
        if (visible == frame.reported) return;
        frame.reported = visible;
        mVisibility.accept(new Visibility(frame.layout, frame.area, SystemClock.uptimeMillis(), visible, frame.ownerProof));
    }

    // A stale snapshot from WMS may draw off-lock, but its BLAST transaction may never be
    // applied without the exact live owner. Queue/canvas work is never under the WM lock.
    void renderProjected(ForwardLayer owner, Layout requested, R1CueSwipe.Offset offset, long time) {
        final Frame f = mFrame;
        final BLASTBufferQueue queue = mBuffers;
        final Surface surface = mSurface;
        if (owner == null || f == null || queue == null || surface == null || !f.applied
                || requested == null || !f.layout.same(requested) || !owner.layout.same(requested)) return;
        synchronized (mCaptureLayerLock) {
            if (!owner.live() || mSubmitted != owner || mLayer != owner.layer || owner.exitInFlight) return;
            owner.exitInFlight=true;
        }
        try {
            if (!queue.syncNextTransaction(tx -> mHandler.execute(() -> {
                try (tx) {
                    synchronized (mCaptureLayerLock) {
                        owner.exitInFlight=false;
                        if (owner.live() && mSubmitted == owner && mLayer == owner.layer
                                && mFrame == f && f.applied && owner.layer.isValid()) tx.apply();
                    }
                }
            }))) {
                synchronized (mCaptureLayerLock) { owner.exitInFlight=false; }
                return;
            }
            final Canvas canvas=surface.lockCanvas(null);
            try { draw(f,canvas,offset,time); } finally { surface.unlockCanvasAndPost(canvas); }
        } catch (RuntimeException unavailable) {
            retireProjected(owner); // Never fall back to an unsynchronized canvas submit.
            Slog.w(TAG,"Cannot complete projected cue exit",unavailable);
        }
    }

    // Keep the current visible strip on a proved same-owner reconnection; invalidate queued
    // old BLAST transactions by identity. The new owner separately obtains a fresh trusted frame.
    void finishInertReuse(ForwardLayer owner) {
        synchronized (mCaptureLayerLock) {
            owner.retired=true;
            if (mSubmitted==owner && mLayer==owner.layer && owner.layer.isValid()) {
                mSubmitted=new ForwardLayer(owner);
            }
        }
    }

    void retireProjected(ForwardLayer owner) {
        synchronized (mCaptureLayerLock) {
            owner.retired=true;
            if (mSubmitted != owner || mLayer != owner.layer || !owner.layer.isValid()) return;
            try (var tx = new SurfaceControl.Transaction()) {
                tx.hide(owner.layer).apply();
            } catch (RuntimeException failure) {
                Slog.w(TAG,"Cannot hide projected cue",failure);
            }
        }
    }

    void retireForward(ForwardLayer forward) {
        synchronized (mCaptureLayerLock) { forward.retired = true; }
    }

    private void parkCurrent(ForwardLayer reference) {
        final Frame previous = mFrame;
        synchronized (mCaptureLayerLock) {
            mParked = new ParkedLayer(reference, mBuffers, mSurface);
            mSubmitted = null;
            mLayer = null;
        }
        mFrame = null;
        mSurface = null;
        mBuffers = null;
        mDrawable = null;
        if (previous != null) revoke(previous);
    }

    private void finishForwardReplacement(ForwardLayer forward) {
        if (mParked == null || mParked.reference != forward) return;
        retireForward(forward);
        releaseParked(false);
    }

    private void releaseParked(boolean remove) {
        final ParkedLayer previous;
        synchronized (mCaptureLayerLock) {
            previous = mParked;
            mParked = null;
        }
        if (previous == null) return;
        if (remove) removeLayer(previous.reference.layer);
        if (previous.surface != null) previous.surface.release();
        if (previous.buffers != null) previous.buffers.destroy();
    }

    private void release() {
        releaseParked(true);
        releaseCurrent();
    }

    private void releaseCurrent() {
        final Frame frame = mFrame;
        mFrame = null;
        if (frame != null) report(frame, true);
        final SurfaceControl prior;
        synchronized (mCaptureLayerLock) {
            prior = mLayer;
            mLayer = null;
            mSubmitted = null;
        }
        if (prior != null) removeLayer(prior);
        if (mSurface != null) mSurface.release();
        if (mBuffers != null) mBuffers.destroy();
        mSurface = null;
        mBuffers = null;
        mDrawable = null;
    }

    private void removeLayer(SurfaceControl layer) {
        try (var transaction = new SurfaceControl.Transaction()) {
            transaction.remove(layer).apply();
        } catch (RuntimeException e) {
            Slog.w(TAG, "Cannot remove rotation cue", e);
        }
    }
}
