package com.android.server.wm;

/** Per-display rendering state; never holds a gesture, permission or requested rotation. */
final class R1RotationVisualAnchor {
    private R1GestureRotationGate.Cue bound;
    private int physical;
    void bind(R1GestureRotationGate.Cue cue, int stableGrip) {
        if (cue == null || cue.equals(bound)) return;
        physical = stableGrip >= 0 && stableGrip < 4 ? stableGrip
                : cue.type() == R1GestureRotationGate.Type.SUGGESTION
                        ? cue.targetRotation() : cue.currentRotation();
        bound = cue;
    }
    R1GestureRotationGate.VisualPose pose(R1GestureRotationGate.Cue cue, int surface,
            int stableGrip) {
        if (cue == null || !cue.equals(bound)) return null;
        if (stableGrip >= 0 && stableGrip < 4) physical = stableGrip;
        return R1GestureRotationGate.VisualPose.of(surface, physical);
    }
    void clear() { bound = null; }
}
