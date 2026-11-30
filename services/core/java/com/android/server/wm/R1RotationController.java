package com.android.server.wm;

import android.graphics.Insets;
import android.os.SystemClock;
import android.view.DisplayInfo;
import android.view.Choreographer;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.WindowInsets;
import static android.view.WindowManager.LayoutParams.TYPE_BASE_APPLICATION;
import android.view.accessibility.AccessibilityManager;
import java.util.concurrent.Executor;

/** Local WM authority. No application entry point or Settings write. All fields under WM lock. */
final class R1RotationController {
    private static final int NONE = -1;
    private static final long SUGGESTION_MS = 5_000;
    private static final long APPLY_MS = 2_500;
    private static final long FORWARD_VISUAL_MS = 850;
    private final DisplayContent mDisplay;
    private final WindowManagerService mService;
    private final DisplayRotation mRotation;
    private final R1GestureRotationGate mGate = new R1GestureRotationGate();
    private final R1FrictionGesture mGesture = new R1FrictionGesture();
    private final R1CueSwipe mDismiss = new R1CueSwipe();
    private final Executor mHandlerExecutor;
    private final R1RotationIndicator mIndicator;
    private R1GestureRotationGate.Focus mFocus;
    private Task mTask;
    private long mEpoch;
    private long mSignal;
    private int mLastTarget = NONE;
    private int mLastStableGrip = NONE;
    private long mArmedUptime;
    private R1GestureRotationGate.Cue mVisibleCue;
    private R1GestureRotationGate.Cue mDrawnCue;
    private R1RotationIndicator.Layout mRenderingLayout;
    private R1RotationIndicator.Visibility mPresented;
    private SwipeVisual mSwipeVisual;
    private EdgeVisual mEdgeVisual;
    private R1GestureRotationGate.Cue mWaitingEntry;
    private R1GestureRotationGate.Cue mReturnEntrySkip;
    private static final long ENTER_MS = 190, LEAVE_MS = 180;

    private static final class ExitProjection {
        final R1GestureRotationGate.Intent intent;
        final R1RotationIndicator.ForwardLayer layer;
        final int grip;
        R1RotationIndicator.Layout projectedRaw;

        ExitProjection(R1GestureRotationGate.Intent intent,
                R1RotationIndicator.ForwardLayer layer, int grip) {
            this.intent = intent;
            this.layer = layer;
            this.grip = grip;
        }
    }

    private record EdgeVisual(R1RotationIndicator.Layout layout, R1GestureRotationGate.Focus focus,
            R1CueSwipe.Offset anchor, R1CueSwipe.Tween tween, boolean entering, long appearance,
            ExitProjection projection) {
        R1CueSwipe.Offset offset(long uptime) {
            final var d = R1CueSwipe.Area.vector(R1CueSwipe.Direction.UP,
                    tween.value(uptime), layout.pose().angle());
            return new R1CueSwipe.Offset(anchor.x() + d.x(), anchor.y() + d.y());
        }
    }
    private boolean mNeutralFrameNeeded, mVisualFramePosted;

    private record SwipeVisual(R1RotationIndicator.Layout layout, R1GestureRotationGate.Focus focus,
            R1CueSwipe.Area area, R1CueSwipe.Direction direction, float position,
            R1CueSwipe.Tween tween, boolean departure, long appearanceTime) {
        R1CueSwipe.Offset offset(long uptime) {
            return area.offset(direction, tween == null ? position : tween.value(uptime));
        }
    }
    private R1GestureRotationGate.Intent mPending;
    private long mPendingUntil;
    private int mHeld = NONE;
    private int mOriginalSetting = NONE;
    private boolean mComputing, mUsedPreferred, mSelected, mReceiptAdded;
    private boolean mRefreshPosted;
    private int mConfigDepth;
    private R1GestureRotationGate.Intent mConfigCause;
    private long mAppliedId;
    private final R1RotationVisualAnchor mVisualAnchor = new R1RotationVisualAnchor();
    // A rendered and subsequently superseded cue may only leave; it can never become active.
    private record Superseded(ActivityRecord activity, Task task, WindowProcessController process,
            WindowState outgoing, int uid, int user, int rotation,
            R1RotationIndicator.Layout layout, R1RotationIndicator.ForwardLayer layer,
            R1CueSwipe.Tween tween, long appearance, long preRelaunchSequence,
            R1RotationIndicator.Layout projectedGeometry) {}
    private Superseded mSuperseded;
    // Separate native ActivityRecord callback required to carry pixels across a missing window.
    private Superseded mSupersededGapProof;
    void relaunchStarted(ActivityRecord a) {
        if (mSuperseded != null && mSuperseded.activity()==a &&
                (mSupersededGapProof != null || a.mR1RelaunchSequence != mSuperseded.preRelaunchSequence()+1))
            dropSuperseded();
        if ((mRelayout!=null && mRelayout.activity()==a) || (mHandoff!=null && mHandoff.activity()==a))
            invalidate(); // An older rotation/config receipt cannot name this second relaunch.
    }

    private void proveSupersededRelaunch(ActivityRecord activity, int from, int to) {
        final var e = mSuperseded;
        if (e == null || mSupersededGapProof != null || mConfigDepth != 1 || activity != e.activity()
                || activity.mR1RelaunchSequence != e.preRelaunchSequence()+1
                || activity.mPendingRelaunchCount != 1 || from != e.layout().rotation()
                || to != e.rotation() || mDisplay.mCurrentFocus != e.outgoing()
                || !mayFinish(e)) return;
        mSupersededGapProof = e;
    }

    private void dropSuperseded() {
        if (mSuperseded == null) return;
        mIndicator.retireProjected(mSuperseded.layer());
        mSuperseded = null;
        mSupersededGapProof = null;
        scheduleIndicator(0);
    }

    private boolean mayFinish(Superseded e) {
        if (e == null || !e.layer().live() || !isEligibleDisplay() || actual() != e.rotation()
                || mDisplay.getDisplayInfo().rotation != e.rotation()
                || !e.projectedGeometry().same(currentRawFor(e.layout()))
                || (mSupersededGapProof == e && e.activity().mR1RelaunchSequence != e.preRelaunchSequence()+1)
                || mDisplay.topRunningActivity() != e.activity()
                || e.activity().getTask() != e.task() || e.activity().getDisplayContent() != mDisplay
                || e.activity().app != e.process() || e.activity().mUserId != e.user()
                || mService.mAmInternal.getCurrentUserId() != e.user()
                || !e.activity().matchParentBounds()) return false;
        final WindowState w = mDisplay.mCurrentFocus;
        if (w == null || w == e.outgoing() && (w.mRemoved || w.mAnimatingExit))
            return e == mSupersededGapProof && e.activity().isRelaunching();
        return (w == e.outgoing() || e == mSupersededGapProof
                && (e.outgoing().mRemoved || e.outgoing().mAnimatingExit))
                && w.mActivityRecord == e.activity() && w.mSession.mProcess == e.process()
                && w.mOwnerUid == e.uid() && w.mAttrs.type == TYPE_BASE_APPLICATION
                && w == e.activity().findMainWindow(false) && readFocus() != null;
    }

    private void projectSuperseded(int old, int rotation, SurfaceControl.Transaction t) {
        final var l = mRenderingLayout;
        if (old == rotation || mVisibleCue == null || mVisibleCue.currentRotation() != old
                || mPresented == null || l == null || !l.same(mPresented.layout())
                || mDrawnCue != mVisibleCue || mSwipeVisual != null || mEdgeVisual != null
                || mFocus == null || mForwardVisual != null || mPending != null) return;
        final WindowState w = mDisplay.mCurrentFocus;
        if (w == null || w != mFocus.window() || w.mAttrs.type != TYPE_BASE_APPLICATION
                || w.mActivityRecord == null || w.mActivityRecord.findMainWindow(false) != w
                || w.mActivityRecord.app == null || w.mSession.mProcess != w.mActivityRecord.app
                || mTask == null || mTask != w.mActivityRecord.getTask() || readFocus() != mFocus)
            return;
        final long start = now();
        final var layer = mIndicator.claimForward(l, start + LEAVE_MS);
        if (layer == null) return;
        if (!mIndicator.transformForward(layer, mDisplay.getDisplayInfo(), t)) {
            mIndicator.retireForward(layer);
            return;
        }
        mSuperseded = new Superseded(w.mActivityRecord, mTask, w.mActivityRecord.app, w,
                w.mOwnerUid, mFocus.user(), rotation, l, layer,
                R1CueSwipe.Tween.edge(0, R1RotationCueDrawable.edgeTravel(l.density()/160f),
                        SystemClock.uptimeMillis(), LEAVE_MS),
                Math.min(start, mVisibleCue.deadline() - 1), w.mActivityRecord.mR1RelaunchSequence, currentRawFor(l));
        // Revoke now. Never wait for a pointer or a future compositor callback to withdraw.
        mGate.onFrame(frame(rotation), start);
        publishCue(null);
        scheduleVisualFrame();
    }

    private record StableRelayout(R1GestureRotationGate.Focus focus, ActivityRecord activity,
            Task task, WindowProcessController process, WindowState old, int uid,
            R1RotationIndicator.Layout layout, long until, long relaunchSequence) {}
    private StableRelayout mRelayout;
    private R1RotationIndicator.ForwardLayer mParkedRelayoutLayer;
    private void closeStableLease(boolean sameOwner) {
        if (mParkedRelayoutLayer==null) return;
        if (sameOwner) mIndicator.finishInertReuse(mParkedRelayoutLayer);
        else mIndicator.retireProjected(mParkedRelayoutLayer);
        mParkedRelayoutLayer=null;
    }
    private boolean mRelayoutParked, mAwaitingRelayoutFrame, mRelayoutVisualLost;
    private long mProofSequence, mOwnerProof, mRelayoutValidDownAfter=-1;

    private boolean isRelayoutOwner(StableRelayout r) {
        final var a = r.activity();
        return isEligibleDisplay() && a.mR1RelaunchSequence==r.relaunchSequence() && now() < r.until() && r.focus() == mFocus && mTask == r.task()
                && a.getTask() == r.task() && a.app == r.process() && a.getDisplayContent() == mDisplay
                && mDisplay.topRunningActivity() == a && a.mUserId == mService.mAmInternal.getCurrentUserId()
                && a.matchParentBounds() && actual() == r.layout().rotation()
                && r.layout().same(currentRawFor(r.layout())) && mPending == null
                && mRotation.r1CanUseTemporaryRotation(r.layout().cue().targetRotation())
                && (r.layout().cue().type() != R1GestureRotationGate.Type.SUGGESTION
                    || mRotation.r1ProposalIsStillValid(r.layout().cue().targetRotation()));
    }
    private boolean isStableGap() {
        final var r = mRelayout;
        if (r == null || !isRelayoutOwner(r)) return false;
        final WindowState w = mDisplay.mCurrentFocus;
        return (w == null || w == r.old()) && (r.old().mRemoved || r.old().mAnimatingExit
                || r.activity().isRelaunching()) && readFocus() == null;
    }
    private void proveStableRelayout(ActivityRecord activity, int from, int to) {
        if (from != to || mRelayout != null || !isEligibleDisplay() || actual()!=to
                || mFocus == null || mFocus.activity()!=activity || mDisplay.topRunningActivity()!=activity
                || mTask == null || activity.getTask()!=mTask || activity.getDisplayContent()!=mDisplay
                || activity.app == null || activity.mPendingRelaunchCount!=1 || readFocus()!=mFocus
                || mHandoff!=null || mPending!=null || mSwipeVisual!=null || mEdgeVisual!=null
                || mVisibleCue==null || mRenderingLayout==null || mPresented==null
                || mRenderingLayout.cue()!=mVisibleCue || !mRenderingLayout.same(mPresented.layout())
                || mVisibleCue.currentRotation()!=from || now()>=mVisibleCue.deadline()) return;
        final WindowState w=mDisplay.mCurrentFocus;
        if (w==null || w!=activity.findMainWindow(false) || w.mAttrs.type!=TYPE_BASE_APPLICATION
                || w.mSession.mProcess!=activity.app) return;
        final var r=new StableRelayout(mFocus,activity,mTask,activity.app,w,w.mOwnerUid,
                mRenderingLayout,Math.min(mVisibleCue.deadline(),now()+APPLY_MS),activity.mR1RelaunchSequence);
        mRelayout=r;
        mRelayoutVisualLost=false;
        clearPresentation();
        mGesture.cancel();
        mService.mH.postDelayed(()->{
            synchronized(mService.mGlobalLock) {
                if (mRelayout == r) {
                    mRelayout = null;
                    if (r.activity().isRelaunching()) {
                        invalidate();
                        return; // Proof expired while replacement is still unresolved.
                    }
                    if (!mRelayoutParked && readFocus() == mFocus && mFocus == r.focus()
                                && mVisibleCue == r.layout().cue() && now() < mVisibleCue.deadline()) {
                        mOwnerProof = ++mProofSequence;
                        mAwaitingRelayoutFrame = true;
                        mNeutralFrameNeeded = true;
                        final var di = mDisplay.getDisplayInfo();
                        mGesture.arm(++mSignal, di.logicalWidth, di.logicalHeight);
                        mArmedUptime = SystemClock.uptimeMillis();
                    }
                    focusChanged();
                    scheduleIndicator(0);
                }
            }
        },Math.max(1,r.until()-now()));
    }
    private boolean recoverRelayout(R1GestureRotationGate.Focus next) {
        final var r=mRelayout;
        if(r==null || !isRelayoutOwner(r) || next==null) return false;
        final WindowState w=(WindowState)next.window();
        if (w==r.old() || !(r.old().mRemoved || r.old().mAnimatingExit)
                || w.mActivityRecord!=r.activity() || w.mSession.mProcess!=r.process()
                || w.mOwnerUid!=r.uid() || w.mAttrs.type!=TYPE_BASE_APPLICATION
                || r.activity().findMainWindow(false)!=w) return false;
        final var renewed=new R1GestureRotationGate.Focus(w,r.activity(),next.user(),next.display(),mFocus.epoch());
        final var frame=new R1GestureRotationGate.Frame(renewed,actual(),true,true,true);
        final var cue=r.layout().cue();
        if (!mGate.transferLiveCue(mFocus,renewed,cue,frame,now())) return false;
        closeStableLease(true);
        mFocus=renewed;
        mRelayout=null;
        mRelayoutParked=false;
        publishCue(null);
        publishCue(cue);
        mWaitingEntry=null;
        mNeutralFrameNeeded=true;
        mOwnerProof=++mProofSequence;
        mAwaitingRelayoutFrame=true;
        return true;
    }

    private Handoff mHandoff;
    private HandoffVisual mHandoffVisual;

    private record HandoffVisual(Handoff proof, R1RotationIndicator.Layout layout) {}

    private static final class ForwardVisual {
        final R1GestureRotationGate.Intent intent;
        final R1GestureRotationGate.Focus focus;
        final R1RotationIndicator.ForwardLayer layer;
        final int grip;
        boolean remapped;

        ForwardVisual(R1GestureRotationGate.Intent intent, R1GestureRotationGate.Focus focus,
                R1RotationIndicator.ForwardLayer layer, int grip) {
            this.intent = intent;
            this.focus = focus;
            this.layer = layer;
            this.grip = grip;
        }
    }

    private ForwardVisual mForwardVisual;

    SurfaceControl[] acquireLayersForRotationCapture() {
        return mIndicator.acquireLayersForRotationCapture();
    }

    private void stopForward() {
        if (mForwardVisual == null) return;
        mIndicator.retireForward(mForwardVisual.layer);
        mForwardVisual = null;
        scheduleIndicator(0);
    }

    private void expireForward(ForwardVisual proof) {
        synchronized (mService.mGlobalLock) {
            if (mForwardVisual != proof) return;
            final long remaining = proof.layer.until - now();
            if (remaining <= 0) stopForward();
            else mService.mH.postDelayed(() -> expireForward(proof), remaining);
        }
    }

    private boolean sameForwardOwner(ForwardVisual f) {
        final int grip = mRotation.r1ReadNativeGrip();
        return mFocus != null && f.focus.activity() == mFocus.activity()
                && f.focus.epoch() == mFocus.epoch() && f.focus.user() == mFocus.user()
                && f.focus.display() == mFocus.display() && isEligibleDisplay()
                && (grip == f.grip || grip == NONE && mLastStableGrip == f.grip);
    }

    private ForwardVisual currentForward(R1GestureRotationGate.Cue cue) {
        final var f = mForwardVisual;
        if (f == null) return null;
        if (!f.layer.live() || !sameForwardOwner(f)
                || (mPending != f.intent && mAppliedId != f.intent.id())
                || actual() != (f.remapped ? f.intent.to() : f.intent.from())
                || cue != null && (!f.remapped || cue.type() != R1GestureRotationGate.Type.RETURN
                        || cue.currentRotation() != f.intent.to()
                        || cue.targetRotation() != f.intent.from())) {
            stopForward();
            return null;
        }
        return f;
    }

    private record Handoff(R1GestureRotationGate.Intent cause, WindowState outgoing,
            ActivityRecord activity, Task task, WindowProcessController process, long until) {}


    R1RotationController(DisplayContent display, DisplayRotation rotation,
            WindowManagerService service) {
        mDisplay = display;
        mRotation = rotation;
        mService = service;
        mHandlerExecutor = command -> mService.mH.post(command);
        mIndicator = new R1RotationIndicator(display, mHandlerExecutor, this::onVisibility);
    }

    private static long now() { return SystemClock.elapsedRealtime(); }

    private boolean isEligibleDisplay() {
        return mDisplay.isDefaultDisplay && mDisplay.getDisplayPolicy().isScreenOnFully()
                && !mDisplay.isKeyguardLocked()
                && mService.mRoot.getTopFocusedDisplayContent() == mDisplay;
    }

    private R1GestureRotationGate.Focus readFocus() {
        final WindowState win = mDisplay.mCurrentFocus;
        if (!isEligibleDisplay() || win == null || !win.isVisible()
                || win.mRemoved || win.mAnimatingExit
                || win.inMultiWindowMode() || win.mActivityRecord == null
                || mService.mEmbeddedWindowController.getByHostWindow(win) != null
                || !win.mActivityRecord.matchParentBounds() || mDisplay.topRunningActivity() != win.mActivityRecord
                || win.mActivityRecord.mUserId != mService.mAmInternal.getCurrentUserId()) return null;
        final Task task = win.mActivityRecord.getTask();
        if (task == null) return null;
        if (mFocus != null && mFocus.window() == win && mFocus.activity() == win.mActivityRecord
                && mTask == task) return mFocus;
        return new R1GestureRotationGate.Focus(win, win.mActivityRecord,
                win.mActivityRecord.mUserId, mDisplay.getDisplayId(), mEpoch + 1);
    }

    private R1GestureRotationGate.Frame frame(int actual) {
        return new R1GestureRotationGate.Frame(mFocus, actual, mFocus != null,
                mFocus != null, mFocus != null);
    }

    private int actual() { return mDisplay.getWindowConfiguration().getRotation(); }

    void invalidate() {
        invalidate(false);
    }

    private void invalidate(boolean keepExitPixels) {
        if (!keepExitPixels || !mayFinish(mSuperseded)) dropSuperseded();
        closeStableLease(false);
        mRelayout=null; mRelayoutParked=false; mAwaitingRelayoutFrame=false;
        mVisualAnchor.clear();
        stopForward();
        if (mFocus == null && mPending == null && mHeld == NONE && mVisibleCue == null
                && mSwipeVisual == null && mEdgeVisual == null && mHandoffVisual == null
                && mReturnEntrySkip == null) return;
        // A released visual tail is never retained across focus, lock, display or task changes.
        if (mSwipeVisual != null || mEdgeVisual != null || mHandoffVisual != null) {
            mSwipeVisual = null;
            mEdgeVisual = null;
            mHandoffVisual = null;
            mNeutralFrameNeeded = false;
            scheduleIndicator(0);
        }
        final boolean restore = mPending != null || mHeld != NONE;
        mFocus = null;
        mTask = null;
        mEpoch++;
        mLastTarget = NONE;
        mLastStableGrip = NONE;
        mHeld = NONE;
        mOriginalSetting = NONE;
        mPending = null;
        mReturnEntrySkip = null;
        mSelected = mReceiptAdded = false;
        mConfigCause = null;
        mHandoff = null;
        mAppliedId = 0;
        mGate.onFrame(frame(actual()), now());
        mGesture.cancel();
        publishCue(null);
        if (restore) mService.mH.post(() ->
                mService.updateRotation(false /* alwaysSendConfiguration */, false /* forceRelayout */));
    }

    private boolean refreshFocus() {
        final R1GestureRotationGate.Focus focus = readFocus();
        if (focus != mFocus) {
            if (recoverRelayout(focus)) return true;
            if (isStableGap()) {
                if (!mRelayoutParked && !mRelayoutVisualLost) {
                    mParkedRelayoutLayer = mIndicator.claimForward(mRelayout.layout(),mRelayout.until());
                    if (mParkedRelayoutLayer==null) { invalidate(); return false; }
                }
                mRelayoutParked=true;
                publishCue(null); // No active input route, old visual only.
                return false;
            }
            if (canRetainHandoff()) {
                if (focus != null && isIncomingMain((WindowState) focus.window())) {
                    final var previous = mFocus;
                    mFocus = new R1GestureRotationGate.Focus(focus.window(), focus.activity(),
                            focus.user(), focus.display(), previous.epoch());
                    mGate.transferFocus(previous, mFocus);
                    final var exit = mEdgeVisual;
                    // Transfer only an inert, explicitly matched reverse exit. Its original
                    // clock and frame geometry do not change with a configuration replacement.
                    if (exit != null && !exit.entering() && exit.focus() == previous
                            && exit.projection() != null
                            && exit.projection().intent == mHandoff.cause
                            && reverseExitHasProvenProjection(exit)) {
                        mEdgeVisual = new EdgeVisual(exit.layout(), mFocus, exit.anchor(),
                                exit.tween(), false, exit.appearance(), exit.projection());
                    }
                    final HandoffVisual bridge = mHandoffVisual;
                    mHandoffVisual = null;
                    mHandoff = null;
                    publishCue(null);
                    // Proven same transaction/window owner only. Keep pixels on the same Surface
                    // if the cue identity/deadline/pose are unchanged. Old proof can't travel.
                    if (bridge != null) {
                        final var live = mGate.cue(frame(actual()), now());
                        final var previousCue = bridge.layout().cue();
                        if (previousCue.equals(live)
                                && bridge.layout().same(currentLayout(previousCue))) {
                            publishCue(previousCue);
                            mWaitingEntry = null;
                            mNeutralFrameNeeded = true;
                        }
                        scheduleIndicator(0);
                    }
                    return true;
                }
                if (isHandoffGap()) {
                    parkHandoffVisual();
                    publishCue(null);
                    return false;
                }
            }
            invalidate(mayFinish(mSuperseded));
            if (focus != null) {
                final WindowState w = (WindowState) focus.window();
                mFocus = new R1GestureRotationGate.Focus(w, w.mActivityRecord, focus.user(),
                        focus.display(), mEpoch);
                mTask = w.mActivityRecord.getTask();
            }
        }
        return mFocus != null;
    }

    void focusChanged() {
        refreshFocus();
        updateCue(now());
    }

    void beginConfigurationDispatch() {
        if (++mConfigDepth == 1) mConfigCause = null;
    }

    void endConfigurationDispatch() {
        if (--mConfigDepth == 0) mConfigCause = null;
    }

    void rotationRelaunch(ActivityRecord activity, int from, int to) {
        proveSupersededRelaunch(activity, from, to);
        proveStableRelayout(activity, from, to);
        final var cause = mConfigCause;
        if (mConfigDepth != 1 || cause == null || cause != mPending || mHandoff != null
                || !mReceiptAdded || !isEligibleDisplay() || now() >= mPendingUntil
                || actual() != to || cause.from() != from || cause.to() != to
                || mFocus == null || mFocus.activity() != activity || mDisplay.topRunningActivity() != activity
                || mFocus.window() != mDisplay.mCurrentFocus || activity.getTask() != mTask
                || activity.mUserId != mService.mAmInternal.getCurrentUserId()
                || activity.getDisplayContent() != mDisplay || activity.mPendingRelaunchCount != 1
                || activity.app == null) return;
        final WindowState outgoing = mDisplay.mCurrentFocus;
        if (outgoing.mAttrs.type != TYPE_BASE_APPLICATION
                || activity.findMainWindow(false /* includeStartingApp */) != outgoing
                || outgoing.mSession.mProcess != activity.app) return;
        final var proof = new Handoff(cause, outgoing, activity, mTask, activity.app, mPendingUntil);
        mHandoff = proof;
        mService.mH.postDelayed(() -> expireHandoff(proof), Math.max(1, proof.until - now()));
    }

    private boolean canRetainHandoff() {
        final Handoff h = mHandoff;
        return h != null && now() < h.until && mFocus != null && mFocus.window() == h.outgoing
                && mFocus.activity() == h.activity && actual() == h.cause.to()
                && (mPending == h.cause || mAppliedId == h.cause.id())
                && isEligibleDisplay() && mDisplay.topRunningActivity() == h.activity
                && h.activity.getDisplayContent() == mDisplay
                && h.activity.getTask() == h.task && h.task == mTask
                && h.activity.mUserId == mService.mAmInternal.getCurrentUserId()
                && h.activity.app == h.process && h.activity.matchParentBounds()
                && mRotation.r1CanUseTemporaryRotation(h.cause.to());
    }

    private void parkHandoffVisual() {
        final var old = mVisibleCue;
        if (mHandoffVisual != null || old == null || old.type() != R1GestureRotationGate.Type.RETURN
                || now() >= old.deadline() || mDrawnCue != old
                || mSwipeVisual != null || mEdgeVisual != null) return;
        final var layout = currentLayout(old);
        if (layout != null && layout.same(mRenderingLayout)) {
            mHandoffVisual = new HandoffVisual(mHandoff, layout);
        }
    }

    private HandoffVisual currentBridge() {
        final var b = mHandoffVisual;
        if (b == null) return null;
        if (b.proof() != mHandoff || !canRetainHandoff() || !isHandoffGap()
                || now() >= b.layout().cue().deadline()
                || !b.layout().same(currentLayout(b.layout().cue()))) {
            mHandoffVisual = null;
            return null;
        }
        return b;
    }

    private boolean isHandoffGap() {
        if (mHandoff == null) return false;
        final Handoff h = mHandoff;
        final WindowState win = mDisplay.mCurrentFocus;
        return (win == null || win == h.outgoing)
                && (h.outgoing.mRemoved || h.outgoing.mAnimatingExit || h.activity.isRelaunching());
    }

    private boolean isIncomingMain(WindowState win) {
        final Handoff h = mHandoff;
        return h != null && win != h.outgoing && (h.outgoing.mRemoved || h.outgoing.mAnimatingExit)
                && win.mActivityRecord == h.activity && win.mSession.mProcess == h.process
                && win.mOwnerUid == h.outgoing.mOwnerUid && win.mAttrs.type == TYPE_BASE_APPLICATION
                && h.activity.findMainWindow(false /* includeStartingApp */) == win;
    }

    private void expireHandoff(Handoff proof) {
        synchronized (mService.mGlobalLock) {
            if (mHandoff != proof) return;
            final long remaining = proof.until - now();
            if (remaining > 0) {
                mService.mH.postDelayed(() -> expireHandoff(proof), remaining);
                return;
            }
            mHandoff = null;
            focusChanged();
        }
    }

    void proposal(int target, boolean valid, long whenElapsed) {
        final boolean focused = refreshFocus();
        if ((focused || canRetainHandoff() && isHandoffGap()) && target >= 0 && target < 4
                && mRotation.r1ReadNativeGrip() == target) {
            // Retain real stable sensor events even between surfaces or before commit.
            mLastStableGrip = target;
            if (mForwardVisual != null && mForwardVisual.grip != target) stopForward();
        }
        if (!focused) return;
        final long time = now();
        if (target == mLastTarget && valid) return;
        mLastTarget = valid ? target : NONE;
        mGate.onProposal(frame(actual()), mFocus, ++mSignal, target, valid, time,
                whenElapsed + suggestionTimeout());
        updateCue(time);
    }

    private long suggestionTimeout() {
        final AccessibilityManager manager =
                mService.mContext.getSystemService(AccessibilityManager.class);
        return manager == null ? SUGGESTION_MS : manager.getRecommendedTimeoutMillis(
                (int) SUGGESTION_MS, AccessibilityManager.FLAG_CONTENT_TEXT
                        | AccessibilityManager.FLAG_CONTENT_ICONS);
    }

    private void updateCue(long time) {
        updateCue(time, null);
    }

    private void updateCue(long time, R1GestureRotationGate.Intent accepted) {
        if (mReturnEntrySkip != null && time >= mReturnEntrySkip.deadline()) {
            mReturnEntrySkip = null;
        }
        if (isStableGap() || canRetainHandoff() && isHandoffGap()) {
            publishCue(null);
            return;
        }
        final var frame = frame(actual());
        final var before = mVisibleCue;
        var cue = mGate.cue(frame, time);
        if (cue != null && cue.type() == R1GestureRotationGate.Type.SUGGESTION
                && !mRotation.r1ProposalIsStillValid(cue.targetRotation())) {
            // Also fail closed at draw/touch time if invalidation had no producer callback.
            mLastTarget = NONE;
            mGate.onProposal(frame, mFocus, ++mSignal, NONE, false, time, time);
            cue = null;
        }
        final boolean normalClose = before != null && cue == null
                && (time >= before.deadline()
                        || accepted == null && before.type() == R1GestureRotationGate.Type.SUGGESTION
                                && mPending == null
                        || accepted != null && accepted.type() == R1GestureRotationGate.Type.RETURN);
        final EdgeVisual exit = normalClose ? normalExit(before, time, accepted) : null;
        // All normal visual exits follow the same path, after logical authority is revoked.
        publishCue(cue);
        if (exit != null) {
            mEdgeVisual = exit;
            scheduleVisualFrame();
        }
    }

    private EdgeVisual normalExit(R1GestureRotationGate.Cue old, long nowElapsed,
            R1GestureRotationGate.Intent accepted) {
        // Exit from precisely the last drawn edge. A new sensor pose can be the reason
        // the old suggestion was withdrawn; it must not move or skip that outgoing frame.
        final var layout = mRenderingLayout;
        if (mDrawnCue != old || !isEligibleDisplay() || mFocus == null || layout == null
                || layout.cue() != old || !layout.same(currentRawFor(layout))) return null;
        final long uptime = SystemClock.uptimeMillis();
        var anchor = R1CueSwipe.Offset.ZERO;
        if (mSwipeVisual != null) anchor = mSwipeVisual.offset(uptime);
        else if (mEdgeVisual != null) anchor = mEdgeVisual.offset(uptime);
        float d = R1RotationCueDrawable.edgeTravel(layout.density() / 160f);
        ExitProjection projection = null;
        if (accepted != null && accepted.type() == R1GestureRotationGate.Type.RETURN
                && mEdgeVisual == null && mSwipeVisual == null && mLastStableGrip != NONE
                && mPresented != null && layout.same(mPresented.layout())) {
            final var layer = mIndicator.claimForward(layout, nowElapsed + LEAVE_MS);
            if (layer != null) {
                projection = new ExitProjection(accepted, layer, layout.pose().gripRotation());
            }
        }
        return new EdgeVisual(layout, mFocus, anchor, R1CueSwipe.Tween.edge(0, d, uptime, LEAVE_MS),
                false, Math.min(nowElapsed, old.deadline() - 1), projection);
    }

    private void publishCue(R1GestureRotationGate.Cue cue) {
        if (java.util.Objects.equals(cue, mVisibleCue)) return;
        if (cue != null) {
            dropSuperseded();
            final int grip = mRotation.r1ReadNativeGrip();
            mVisualAnchor.bind(cue, grip >= 0 && grip < 4 ? grip : mLastStableGrip);
        }
        mAwaitingRelayoutFrame=false; mOwnerProof=0; mRelayoutValidDownAfter=-1;
        mVisibleCue = cue;
        mSwipeVisual = null;
        mEdgeVisual = null;
        final boolean sameAcceptedTurn = cue != null && cue.equals(mReturnEntrySkip);
        if (cue != null) mReturnEntrySkip = null;
        mWaitingEntry = sameAcceptedTurn ? null : cue;
        mNeutralFrameNeeded = false;
        mDrawnCue = null;
        mRenderingLayout = null;
        clearPresentation();
        mGesture.cancel();
        if (cue != null) {
            final DisplayInfo di = mDisplay.getDisplayInfo();
            mGesture.arm(++mSignal, di.logicalWidth, di.logicalHeight);
            mArmedUptime = SystemClock.uptimeMillis();
        }
        scheduleIndicator(0);
    }

    private void scheduleIndicator(long delay) {
        if (mRefreshPosted) {
            if (delay != 0) return;
            mService.mH.removeCallbacks(mRefresh);
        }
        mRefreshPosted = true;
        mService.mH.postDelayed(mRefresh, delay);
    }

    // Drawing happens after releasing the WM lock. Never registers an input channel.
    private final Runnable mRefresh = () -> refreshIndicator(false);
    private final Choreographer.FrameCallback mVisualFrame = ignored -> refreshIndicator(true);

    private void scheduleVisualFrame() {
        if (mVisualFramePosted) return;
        mVisualFramePosted = true;
        mHandlerExecutor.execute(() -> Choreographer.getInstance().postFrameCallback(mVisualFrame));
    }

    private R1RotationIndicator.Layout currentLayout() {
        return currentLayout(mVisibleCue);
    }

    private R1RotationIndicator.Layout currentLayout(R1GestureRotationGate.Cue cue) {
        if (cue == null) return null;
        final DisplayInfo di = mDisplay.getDisplayInfo();
        if (di.rotation != cue.currentRotation()) return null;
        final int nativeGrip = mRotation.r1ReadNativeGrip();
        if (nativeGrip >= 0 && nativeGrip < 4) mLastStableGrip = nativeGrip;
        final var pose = mVisualAnchor.pose(cue, di.rotation, nativeGrip);
        return mFocus == null ? null : cueLayout(cue, di, pose, mFocus.user());
    }

    private R1RotationIndicator.Layout cueLayout(R1GestureRotationGate.Cue cue,
            DisplayInfo di, R1GestureRotationGate.VisualPose pose, int userId) {
        final var frames = mDisplay.mDisplayFrames;
        final Insets navigation = frames.mRotation == di.rotation
                && frames.mWidth == di.logicalWidth && frames.mHeight == di.logicalHeight
                ? mDisplay.getInsetsStateController().getRawInsetsState().calculateInsets(
                        frames.mUnrestricted, WindowInsets.Type.navigationBars(), false)
                : Insets.NONE;
        return R1RotationIndicator.Layout.of(cue, di, pose, userId, navigation);
    }

    private void clearPresentation() {
        mPresented = null;
        mDismiss.cancel();
    }

    private void cancelSwipe() {
        mDismiss.cancel();
        if (mSwipeVisual != null && !mSwipeVisual.departure()) {
            mSwipeVisual = null;
            mPresented = null;
            mNeutralFrameNeeded = true;
            scheduleIndicator(0);
        }
    }

    private void onVisibility(R1RotationIndicator.Visibility report) {
        synchronized (mService.mGlobalLock) {
            if (!report.visible() && mRelayout!=null && mRelayout.layout().same(report.layout())) {
                mRelayoutVisualLost=true;
                closeStableLease(false);
            }
            if (!report.visible() && mSuperseded != null
                    && mSuperseded.layout().same(report.layout())) dropSuperseded();
            if (mRenderingLayout == null || !mRenderingLayout.same(report.layout())) return;
            if (!report.visible()) {
                if (mOwnerProof != report.ownerProof()) return;
                cancelSwipe();
                clearPresentation();
                return;
            }
            // A different finger must not use the stationary Area while pixels are in motion.
            if (mSwipeVisual != null || mEdgeVisual != null || mNeutralFrameNeeded) return;
            final long time = now();
            if (!refreshFocus()) return;
            updateCue(time);
            final var layout = currentLayout();
            if (layout == null || !layout.same(report.layout()) || report.area() == null
                    || time >= layout.cue().deadline()) return;
            if (mRelayout != null || mOwnerProof != report.ownerProof()) return;
            clearPresentation();
            mPresented = report;
            if (mAwaitingRelayoutFrame) mRelayoutValidDownAfter = report.observedUptime();
            mAwaitingRelayoutFrame=false;
        }
    }

    private R1RotationIndicator.Layout currentRawFor(R1RotationIndicator.Layout shown) {
        return cueLayout(shown.cue(), mDisplay.getDisplayInfo(), shown.pose(),
                shown.userId());
    }

    private boolean reverseExitHasProvenProjection(EdgeVisual e) {
        final var p = e.projection();
        return p != null && p.projectedRaw != null && p.layer.live() && actual() == p.intent.to()
                && (mPending == p.intent || mAppliedId == p.intent.id())
                && p.projectedRaw.same(currentRawFor(e.layout()));
    }

    private boolean hasNormalExitOwner(EdgeVisual e) {
        if (e.focus() != mFocus) return false;
        if (readFocus() == mFocus) return true;
        return e.projection() != null && mHandoff != null
                && e.projection().intent == mHandoff.cause && reverseExitHasProvenProjection(e)
                && canRetainHandoff() && isHandoffGap();
    }

    private void refreshIndicator(boolean visualTick) {
        final R1GestureRotationGate.Cue cue;
        R1RotationIndicator.Layout layout;
        final SwipeVisual visual;
        final EdgeVisual edge;
        final boolean bridgeVisible;
        final R1RotationIndicator.ForwardLayer forwardLayer;
        final long bridgeAppearance;
        final R1CueSwipe.Offset offset;
        final boolean rebuild;
        final R1RotationIndicator.ForwardLayer stableLease;
        final Superseded tail;
        final long ownerProof;
        synchronized (mService.mGlobalLock) {
            if (visualTick) mVisualFramePosted = false;
            else mRefreshPosted = false;
            refreshFocus();
            updateCue(now());
            cue = mVisibleCue;
            ownerProof=mOwnerProof;
            layout = currentLayout();
            if (layout == null || !layout.same(mRenderingLayout)) {
                mRenderingLayout = layout;
                if (mSwipeVisual != null && !mSwipeVisual.departure()) mSwipeVisual = null;
                clearPresentation();
            }
            final long uptime = SystemClock.uptimeMillis();
            if (layout != null && mWaitingEntry == cue) {
                mWaitingEntry = null;
                mEdgeVisual = new EdgeVisual(layout, mFocus, R1CueSwipe.Offset.ZERO,
                        R1CueSwipe.Tween.edge(
                                R1RotationCueDrawable.edgeTravel(layout.density() / 160f),
                                0, uptime, ENTER_MS), true, 0, null);
            }
            var e = mEdgeVisual;
            if (e != null) {
                final var expected = e.entering() ? layout : currentRawFor(e.layout());
                final boolean fixedForProjection = !e.entering() && reverseExitHasProvenProjection(e);
                if (e.focus() != mFocus || !e.entering() && !hasNormalExitOwner(e)
                        || !fixedForProjection && (expected == null || !expected.same(e.layout()))
                        || (!e.entering() && cue != null)) {
                    mEdgeVisual = e = null;
                } else if (e.tween().done(uptime)) {
                    if (e.entering()) {
                        clearPresentation();
                        mNeutralFrameNeeded = true;
                    }
                    mEdgeVisual = e = null;
                } else if (!e.entering()) {
                    layout = e.layout();
                }
            }
            edge = e;
            SwipeVisual v = mSwipeVisual;
            if (v != null) {
                final var matching = v.departure() && cue == null
                        ? currentLayout(v.layout().cue()) : layout;
                if (v.focus() != mFocus || matching == null || !matching.same(v.layout())
                        || mLastStableGrip != NONE
                                && mLastStableGrip != v.layout().pose().gripRotation()
                        || (v.departure() && cue != null)) {
                    mSwipeVisual = v = null;
                } else if (v.tween() != null && v.tween().done(uptime)) {
                    if (!v.departure()) {
                        // Restore a genuine, newly committed neutral first buffer before admitting
                        // the next DOWN. A redraw is never an input-authority acknowledgment.
                        clearPresentation();
                        mNeutralFrameNeeded = true;
                    }
                    mSwipeVisual = v = null;
                } else if (v.departure()) {
                    layout = v.layout();
                }
            }
            visual = v;
            if (!mayFinish(mSuperseded) || cue != null || e != null || v != null) dropSuperseded();
            tail = mSuperseded;
            offset = tail != null ? R1CueSwipe.Area.vector(R1CueSwipe.Direction.UP,
                    tail.tween().value(uptime), tail.layout().pose().angle()) : v != null ? v.offset(uptime) : e != null ? e.offset(uptime)
                    : R1CueSwipe.Offset.ZERO;
            rebuild = mNeutralFrameNeeded && layout != null
                    && (v == null || !v.departure());
            mNeutralFrameNeeded = false;
            final HandoffVisual bridge = cue == null && v == null && e == null
                    ? currentBridge() : null;
            final var parked = mRelayoutParked && !mRelayoutVisualLost && cue==null && isStableGap() ? mRelayout : null;
            stableLease = parked==null ? null : mParkedRelayoutLayer;
            bridgeVisible = bridge != null || parked != null;
            bridgeAppearance = bridgeVisible ? now() : 0L;
            if (bridge != null) layout = bridge.layout();
            if (parked != null) layout = parked.layout();
            if (tail != null) {
                layout = tail.layout(); // Existing old strip, transformed in the exact display transaction.
                scheduleVisualFrame();
            }
            final var forward = currentForward(cue);
            forwardLayer = forward == null ? null : forward.layer;
            final boolean countdown = cue != null && layout != null
                    && cue.type() == R1GestureRotationGate.Type.RETURN;
            if (!countdown && (cue != null || bridgeVisible || forward != null)) {
                scheduleIndicator(50);
            }
            if (countdown || e != null || v != null && v.tween() != null) {
                scheduleVisualFrame();
            }
        }
        final boolean entering = edge != null && edge.entering();
        final boolean departing = tail != null || bridgeVisible || visual != null && visual.departure()
                || edge != null && !edge.entering();
        if (stableLease != null) {
            mIndicator.renderProjected(stableLease, layout, offset, bridgeAppearance);
            return;
        }
        if (tail != null) {
            // No original draw() or unguarded unlockCanvasAndPost path for an obsolete buffer.
            mIndicator.renderProjected(tail.layer(), layout, offset, tail.appearance());
            return;
        }
        final boolean drew = mIndicator.render(layout, offset, departing,
                tail != null ? tail.appearance() : visual != null ? visual.appearanceTime() : edge != null ? edge.appearance()
                        : bridgeAppearance,
                rebuild, entering, forwardLayer, ownerProof);
        synchronized (mService.mGlobalLock) {
            if (cue == mVisibleCue) mDrawnCue = drew ? cue : null;
        }
    }

    /** Based on a stable visible frame, never on the entire overlay strip. */
    private boolean observeDismiss(MotionEvent event, int action, long time) {
        final var shown = mPresented;
        if (shown == null) return false;
        final var layout = currentLayout();
        if (layout == null || !layout.same(shown.layout())) {
            clearPresentation();
            return false;
        }
        // Preserve the existing hardware-provenance gate and exact presented hit region.
        final int badFlags = MotionEvent.FLAG_IS_ACCESSIBILITY_EVENT
                | MotionEvent.FLAG_IS_GENERATED_GESTURE | MotionEvent.FLAG_CANCELED;
        if (event.getPointerCount() != 1 || event.getDeviceId() < 0 || event.isTainted()
                || (event.getFlags() & badFlags) != 0
                || event.getDownTime() <= shown.observedUptime()) {
            cancelSwipe();
            return false;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            if (mSwipeVisual == null) {
                mDismiss.down(shown, shown.area(), event.getPointerId(0), event.getDeviceId(),
                        event.getX(0), event.getY(0), event.getDownTime());
            }
            return false;
        }
        if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) {
            cancelSwipe();
            return false;
        }
        for (int h = 0; h < event.getHistorySize(); h++) {
            final var stroke = mDismiss.sample(shown, event.getPointerId(0), event.getDeviceId(),
                    event.getHistoricalX(0, h), event.getHistoricalY(0, h), event.getDownTime(),
                    event.getHistoricalEventTime(h), false);
            updateSwipeVisual(shown, layout, stroke, time);
        }
        final var stroke = mDismiss.sample(shown, event.getPointerId(0), event.getDeviceId(),
                event.getX(0), event.getY(0), event.getDownTime(), event.getEventTime(),
                action == MotionEvent.ACTION_UP);
        return updateSwipeVisual(shown, layout, stroke, time);
    }

    private boolean updateSwipeVisual(R1RotationIndicator.Visibility shown,
            R1RotationIndicator.Layout layout, R1CueSwipe.Stroke stroke, long time) {
        if (stroke == null) return false;
        final R1CueSwipe.Area area = shown.area();
        final long uptime = SystemClock.uptimeMillis();
        final var direction = stroke.direction();
        final float position = stroke.position();
        if (stroke.phase() == R1CueSwipe.Phase.DRAG) {
            mSwipeVisual = new SwipeVisual(layout, mFocus, area, direction, position,
                    null, false, 0);
            scheduleVisualFrame();
        } else if (stroke.phase() == R1CueSwipe.Phase.DISMISS
                && mGate.dismiss(frame(actual()), layout.cue(), time)) {
            final var safe = layout.safe();
            final float out = area.offscreen(direction, safe.left, safe.top, safe.right, safe.bottom);
            // The logical gate is gone in this exact UP, not on an animation callback.
            // The frozen layout is just an inert visual tail on the existing Surface.
            publishCue(null);
            if (out > position) {
                mSwipeVisual = new SwipeVisual(layout, mFocus, area, direction, position,
                        R1CueSwipe.Tween.depart(position, out, stroke.velocity(), uptime,
                                area.density()), true, time);
                scheduleVisualFrame();
            }
            return true;
        } else if (position > 0) {
            mSwipeVisual = new SwipeVisual(layout, mFocus, area, direction, position,
                    R1CueSwipe.Tween.returnToRest(position, stroke.velocity(), uptime,
                            area.density()), false, 0);
            // Keep a presenter to validate cancellation callbacks during the rebound only;
            // observeDismiss rejects any new coordinate admission until fresh neutral commit.
            scheduleVisualFrame();
        } else {
            cancelSwipe();
        }
        return false;
    }

    void onPointerEvent(MotionEvent event) {
        if (event.getSource() != InputDevice.SOURCE_TOUCHSCREEN
                || event.getDisplayId() != mDisplay.getDisplayId()) return;
        final boolean request;
        synchronized (mService.mGlobalLock) {
            if (mSuperseded != null && (event.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED
                    | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) != 0) dropSuperseded();
            if (mRelayoutParked && (event.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED
                    | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) != 0) { invalidate(); return; }
            if (mVisibleCue == null || !refreshFocus()) return;
            if (mRelayout != null || mAwaitingRelayoutFrame) {
                if ((event.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED
                        | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) != 0) invalidate();
                return;
            }
            final long time = now();
            updateCue(time);
            if (mVisibleCue == null || event.getDownTime() < mArmedUptime
                    || event.getDownTime() <= mRelayoutValidDownAfter) return;
            if ((event.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED
                    | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) != 0) {
                invalidate();
                return;
            }
            final int count = event.getPointerCount();
            final int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_CANCEL
                    || action == MotionEvent.ACTION_POINTER_UP || count > 2) {
                cancelSwipe();
                mGesture.onUpOrCancel();
                return;
            }
            for (int i = 0; i < count; i++) {
                if (event.getToolType(i) != MotionEvent.TOOL_TYPE_FINGER) {
                    cancelSwipe();
                    mGesture.onUpOrCancel();
                    return;
                }
                final WindowState hit =
                        mDisplay.getTouchableWinAtPointLocked(event.getX(i), event.getY(i));
                if (hit != mFocus.window()) {
                    if (hit != null && (count != 1
                            || mVisibleCue.type() != R1GestureRotationGate.Type.RETURN)) {
                        invalidate();
                    } else {
                        // A one-finger stroke into a bar or another hit target is just rejected.
                        // Never turn the app back as a side-effect of an ineligible dismissal.
                        // Actual focus, lock or obscuration still take their earlier boundary.
                        cancelSwipe();
                        mGesture.onUpOrCancel();
                    }
                    return;
                }
            }
            if (observeDismiss(event, action, time)) return;
            if (action == MotionEvent.ACTION_UP) {
                mGesture.onUpOrCancel();
                return;
            }
            if (mDrawnCue != mVisibleCue) return;
            if (action == MotionEvent.ACTION_DOWN && count == 1) {
                mGesture.onDown(pointer(event, 0));
                return;
            }
            if (action == MotionEvent.ACTION_POINTER_DOWN && count == 2) {
                mGesture.onAdditionalPointer(pointer(event, event.getActionIndex()), count);
                return;
            }
            if (action != MotionEvent.ACTION_MOVE || count != 2) return;
            final int target = R1FrictionGesture.quarterTurnTarget(actual(),
                    mGesture.onMove(pointer(event, 0), pointer(event, 1), count, event.getEventTime()));
            if (target == NONE) return;
            final var frame = frame(actual());
            if (mVisibleCue.type() == R1GestureRotationGate.Type.SUGGESTION
                    && !mRotation.r1ProposalIsStillValid(target)) return;
            final var intent = mGate.onRub(frame, new R1GestureRotationGate.Rub(target),
                    time, time + APPLY_MS, mRotation.r1CanUseTemporaryRotation(target));
            if (intent != null) {
                stopForward();
                // References only an actually presented, stationary source buffer; no new
                // input region, callback or hit is attached to the visual bridge.
                if (intent.type() == R1GestureRotationGate.Type.SUGGESTION
                        && mEdgeVisual == null && mSwipeVisual == null && mPresented != null
                        && mLastStableGrip != NONE && mRenderingLayout != null
                        && mRenderingLayout.same(mPresented.layout())) {
                    final var layer = mIndicator.claimForward(mRenderingLayout,
                            Math.min(mVisibleCue.deadline(), time + FORWARD_VISUAL_MS));
                    if (layer != null) {
                        final var proof = new ForwardVisual(intent, mFocus, layer, mLastStableGrip);
                        mForwardVisual = proof;
                        mService.mH.postDelayed(() -> expireForward(proof),
                                Math.max(0, layer.until - time));
                    }
                }
            }
            updateCue(time, intent);
            if (intent == null) return;
            mPending = intent;
            mAppliedId = 0;
            mPendingUntil = time + APPLY_MS;
            mOriginalSetting = mRotation.getUserRotation();
            mSelected = mReceiptAdded = false;
            mService.mH.postDelayed(() -> expireRequest(intent.id()), APPLY_MS);
            request = true;
        }
        if (request) mService.mH.post(() -> mService.updateRotation(
                false /* alwaysSendConfiguration */, false /* forceRelayout */));
    }

    private static R1FrictionGesture.Pointer pointer(MotionEvent e, int index) {
        return new R1FrictionGesture.Pointer(e.getPointerId(index), e.getX(index), e.getY(index));
    }

    void beginRotationDecision() {
        mComputing = true;
        mUsedPreferred = false;
    }

    void endRotationDecision(int old, int rotation) {
        mComputing = false;
        if (mPending != null && !mReceiptAdded) {
            mSelected |= mUsedPreferred && mPending.from() == old && mPending.to() == rotation;
        }
    }

    int preferred(int stock, int orientation) {
        if (!refreshFocus() && !(canRetainHandoff() && isHandoffGap())) return stock;
        final int target = mPending != null && now() < mPendingUntil ? mPending.to() : mHeld;
        if (target == NONE) return stock;
        if (mOriginalSetting != stock || !mRotation.r1CanUseTemporaryRotation(target)
                || !mRotation.r1OrientationMatches(orientation)) {
            invalidate();
            return stock;
        }
        if (mComputing && mPending != null && target == mPending.to()) mUsedPreferred = true;
        return target;
    }

    void surfaceRotation(int old, int rotation, SurfaceControl.Transaction transaction) {
        if (!refreshFocus()) return;
        if (mPending == null) {
            projectSuperseded(old, rotation, transaction);
        }
        if (mPending != null && mSelected && !mReceiptAdded
                && mPending.from() == old && mPending.to() == rotation) {
            final var intent = mPending;
            mReceiptAdded = true;
            if (mConfigDepth == 1) mConfigCause = intent;
            final var f = mForwardVisual;
            if (f != null) {
                if (f.intent == intent && sameForwardOwner(f)
                        && mIndicator.transformForward(f.layer, mDisplay.getDisplayInfo(), transaction)) {
                    f.remapped = true;
                } else {
                    stopForward();
                }
            }
            final var exit = mEdgeVisual;
            if (exit != null && !exit.entering() && exit.projection() != null
                    && exit.projection().intent == intent && exit.focus() == mFocus) {
                final int grip = mRotation.r1ReadNativeGrip();
                if ((grip == exit.projection().grip
                        || grip == NONE && mLastStableGrip == exit.projection().grip)
                        && mIndicator.transformForward(exit.projection().layer,
                                mDisplay.getDisplayInfo(), transaction)) {
                    exit.projection().projectedRaw = currentRawFor(exit.layout());
                } else {
                    mEdgeVisual = null;
                    scheduleIndicator(0);
                }
            }
            transaction.addTransactionCommittedListener(mHandlerExecutor, () -> onCommitted(intent));
        } else if (mPending != null && (!mReceiptAdded || mPending.to() != rotation)
                || mHeld != NONE && mHeld != rotation) {
            invalidate(mayFinish(mSuperseded));
        }
    }

    private void onCommitted(R1GestureRotationGate.Intent intent) {
        synchronized (mService.mGlobalLock) {
            if (!refreshFocus() && !(canRetainHandoff() && isHandoffGap())) return;
            if (mPending != intent) return;
            final long time = now();
            if (actual() != intent.to() || time >= mPendingUntil
                    || !mRotation.r1CanUseTemporaryRotation(intent.to())) {
                invalidate();
                return;
            }
            mPending = null;
            mSelected = mReceiptAdded = false;
            mHeld = intent.to();
            mAppliedId = intent.id();
            final var applied = frame(actual());
            mGate.onApplied(applied, intent.id(), time);
            // onRub accepted only a submitted source frame; mPending object identity plus
            // transaction receipt bind this to that exact forward turn. Retain the cue
            // value until publication if the proven app-configuration handoff is in a gap.
            final var returned = mGate.cue(applied, time);
            if (intent.type() == R1GestureRotationGate.Type.SUGGESTION && returned != null
                    && returned.type() == R1GestureRotationGate.Type.RETURN
                    && returned.currentRotation() == intent.to()
                    && returned.targetRotation() == intent.from()) {
                mReturnEntrySkip = returned;
            }
            updateCue(time);
        }
    }

    private void expireRequest(long id) {
        synchronized (mService.mGlobalLock) {
            if (mPending == null || mPending.id() != id) return;
            final long remaining = mPendingUntil - now();
            if (remaining > 0) {
                mService.mH.postDelayed(() -> expireRequest(id), remaining);
                return;
            }
            mGate.onApplyFailed(id);
            invalidate();
        }
    }
}
