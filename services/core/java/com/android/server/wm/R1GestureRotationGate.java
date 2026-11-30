package com.android.server.wm;

/**
 * Isolated transition model. The eventual implementation is run under the WindowManager lock.
 * Focus identity, layout permission and applied change IDs come from that authority, not from
 * SystemUI, an untrusted package name or the gesture recognizer. No settings are written here.
 */
public final class R1GestureRotationGate {
    public static final long UNDO_MILLIS = 3_000;
    public enum Type { SUGGESTION, RETURN }
    public enum Edge { TOP, RIGHT, BOTTOM, LEFT }

    public record Focus(Object window, Object activity, int user, int display, long epoch) {
        boolean isSame(Focus rhs) {
            return rhs != null && window == rhs.window && activity == rhs.activity
                    && user == rhs.user && display == rhs.display && epoch == rhs.epoch;
        }
    }
    public record Frame(Focus focus, int actual, boolean foreground, boolean screenOn,
            boolean unlocked) {
        boolean operable() {
            return focus != null && focus.window != null && focus.activity != null
                    && foreground && screenOn && unlocked && rotation(actual);
        }
    }
    /** The recognizer supplies a direction; normal pan, pinch and unrelated gestures supply null. */
    public record Rub(int target) {}
    public record Cue(Type type, int currentRotation, int targetRotation, long start,
            long deadline) {
        public double remainingFraction(long now) {
            return Math.max(0, Math.min(1, (double) (deadline - now) / (deadline - start)));
        }
    }
    public record Intent(long id, Focus focus, int from, int to, Type type) {}
    private record Armed(Type type, Focus focus, int from, int to, long start, long through) {}
    private record Requested(Intent intent, Focus focus, long through) {}
    private Armed active;
    private Requested pending;
    private Focus recentFocus;
    private long recentSignal;
    private long nextIntent;

    private static boolean rotation(int r) { return r >= 0 && r < 4; }

    // CoordinateTransforms.transformToRotation(target,current) maps the target logical top edge
    // into the current surface. Android +90deg has target horizontal text reading downward.
    public static int deltaAngle(int current, int target) {
        if (!rotation(current) || !rotation(target)) throw new IllegalArgumentException();
        return ((target - current + 4) % 4) * 90;
    }
    private static boolean isQuarterTurn(int current, int target) {
        final int angle = deltaAngle(current, target);
        return angle == 90 || angle == 270;
    }

    public static Edge edge(int current, int target) {
        return Edge.values()[deltaAngle(current, target) / 90];
    }

    /** Drawing geometry only. The user's holding angle cannot authorize a rotation. */
    record VisualPose(Edge edge, int angle, int gripRotation) {
        static VisualPose of(int surfaceRotation, int stableGrip) {
            final int grip = rotation(stableGrip) ? stableGrip : surfaceRotation;
            final int angle = deltaAngle(surfaceRotation, grip);
            return new VisualPose(R1GestureRotationGate.edge(surfaceRotation, grip), angle, grip);
        }
    }

    /** Capture authoritative policy/decor state for the actual focus. */
    public void onFrame(Frame frame, long now) {
        if (!frame.operable()) {
            active = null;
            pending = null;
            // Keep the last authoritative signal number: old events may not re-arm on the next wake.
            return;
        }
        if (active != null && (!active.focus.isSame(frame.focus)
                || now >= active.through || frame.actual != active.from)) {
            active = null;
        }
        if (pending != null && (!pending.focus.isSame(frame.focus)
                || now >= pending.through || (frame.actual != pending.intent.from
                        && frame.actual != pending.intent.to))) {
            pending = null;
        }
    }

    /**
     * Sequence and deadline are allocated by the platform producer for precisely this focus.
     * Repeat deliveries do not renew it; false withdrawal invalidates only the initial suggestion.
     */
    public void onProposal(Frame current, Focus producer, long signal, int target, boolean valid,
            long now, long deadline) {
        onFrame(current, now);
        if (!current.operable() || producer == null || !producer.isSame(current.focus) || signal <= 0) return;
        if (recentFocus != null && recentFocus.isSame(producer) && signal <= recentSignal) return;
        recentFocus = producer;
        recentSignal = signal;
        if (pending != null || (active != null && active.type == Type.RETURN)) return;
        if (!valid || !rotation(target) || !isQuarterTurn(current.actual, target) || deadline <= now) {
            active = null;
        } else {
            active = new Armed(Type.SUGGESTION, producer, current.actual, target, now, deadline);
        }
    }

    public Cue cue(Frame current, long now) {
        onFrame(current, now);
        if (active == null) return null;
        return new Cue(active.type, active.from, active.to, active.start, active.through);
    }

    /** Withdraw only this cue and its gesture eligibility. Never touch a committed rotation. */
    boolean dismiss(Frame current, Cue expected, long now) {
        final Cue authorized = cue(current, now);
        if (authorized == null || !authorized.equals(expected)) return false;
        active = null;
        return true;
    }

    /**
     * Accepted only in the correct direction and under an already-checked server focus/policy.
     * A nonmatching gesture doesn't change the gate and the underlying app receives it unchanged.
     * applyBy is the bound of the associated real A15 transition, not a user-facing timer.
     */
    public Intent onRub(Frame current, Rub gesture, long now, long applyBy, boolean policyAllows) {
        onFrame(current, now);
        if (gesture == null || active == null || gesture.target != active.to) return null;
        if (!policyAllows || applyBy <= now) { active = null; return null; }
        var result = new Intent(++nextIntent, active.focus, active.from, active.to, active.type);
        active = null;
        pending = new Requested(result, result.focus, applyBy);
        return result;
    }

    // Called exclusively after a scheduled, same-display-rotation WM relaunch has been proved.
    // Cannot issue a new request, rearm an expired cue, or carry a pending rotation transaction.
    boolean transferLiveCue(Focus prior, Focus replacement, Cue expected, Frame next, long now) {
        if (active == null || pending != null || prior == null || replacement == null
                || !next.operable() || !replacement.isSame(next.focus) || !active.focus.isSame(prior)
                || prior.window == replacement.window || prior.activity != replacement.activity
                || prior.user != replacement.user || prior.display != replacement.display
                || prior.epoch != replacement.epoch || next.actual != active.from
                || now >= active.through || !new Cue(active.type, active.from, active.to,
                    active.start, active.through).equals(expected)) return false;
        active = new Armed(active.type, replacement, active.from, active.to, active.start, active.through);
        return true;
    }

    /** Caller proved a config-caused replacement of this exact foreground application's window. */
    void transferFocus(Focus old, Focus replacement) {
        if (old == null || replacement == null || old.window == replacement.window
                || old.activity != replacement.activity || old.user != replacement.user
                || old.display != replacement.display || old.epoch != replacement.epoch) return;
        if (active != null && active.type == Type.RETURN && active.focus.isSame(old)) {
            active = new Armed(active.type, replacement, active.from, active.to,
                    active.start, active.through);
        }
        if (pending != null && pending.focus.isSame(old)) {
            pending = new Requested(pending.intent, replacement, pending.through);
        }
    }

    /**
     * Only a completed, observed, same-token change with the matching WM receipt can open Return.
     * A simple callback or another rotation arriving at the same angle is insufficient.
     */
    public void onApplied(Frame current, long completedId, long now) {
        onFrame(current, now);
        if (pending == null) return;
        Intent requested = pending.intent;
        if (completedId != requested.id || current.actual != requested.to) {
            if (current.actual != requested.from) pending = null;
            return;
        }
        final Focus appliedFocus = pending.focus;
        pending = null;
        if (requested.type == Type.SUGGESTION) {
            active = new Armed(Type.RETURN, appliedFocus, requested.to, requested.from,
                    now, now + UNDO_MILLIS);
        }
    }

    public void onApplyFailed(long id) {
        if (pending != null && pending.intent.id == id) pending = null;
    }
}
