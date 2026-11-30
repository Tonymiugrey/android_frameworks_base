package com.android.server.wm;

/**
 * Original R1 7.2.0.3 rub geometry, as an observation-only recognizer.
 * Adaptations: actual input pointer IDs, no event mutation and one fresh two-pointer
 * stroke per window/cue; radial or same-direction movement isn't taken away from the app.
 */
public final class R1FrictionGesture {
    public static final int NONE = 0, CLOCKWISE = 1, COUNTERCLOCKWISE = -1;
    private static final long ORIGINAL_TIME_LIMIT_MS = 300;
    private static final int DIRECTION_UNKNOWN = 0, DIRECTION_CW = 1, DIRECTION_CCW = 2;
    public record Pointer(int id, float x, float y) {}
    private Pointer first, second, firstFinish, secondFinish;
    private long movedAt = -1;
    private boolean ended = true, armed;
    private float width, height, length, startLength;
    private long cueGeneration;

    public void arm(long newGeneration, float width, float height) {
        if (armed && newGeneration == cueGeneration && width == this.width && height == this.height) {
            return;
        }
        cancel();
        if (newGeneration <= 0 || !(width > 0) || !(height > 0)
                || !Float.isFinite(width) || !Float.isFinite(height)) return;
        cueGeneration = newGeneration;
        this.width = width;
        this.height = height;
        // Original Display.getSize() yielded integers, divided before assignment to float.
        length = ((int)Math.min(width, height)) / 3;
        startLength = length / 10f;
        armed = length > 0;
    }

    public void cancel() {
        armed = false;
        resetStroke();
    }

    private void resetStroke() {
        ended = true;
        movedAt = -1;
        first = second = firstFinish = secondFinish = null;
    }

    public void onDown(Pointer p) {
        resetStroke();
        if (armed && usable(p)) {
            first = p;
            ended = false;
        }
    }

    public void onAdditionalPointer(Pointer p, int activeCount) {
        if (ended) return;
        if (activeCount != 2 || second != null || !usable(p) || first.id == p.id) {
            resetStroke();
        } else {
            second = p;
        }
    }

    public void onUpOrCancel() { resetStroke(); }

    public int onMove(Pointer x, Pointer y, int activeCount, long uptime) {
        if (!armed || ended || first == null || second == null) return NONE;
        if (activeCount != 2 || !usable(x) || !usable(y)) { resetStroke(); return NONE; }
        if (x.id != first.id) { Pointer z=x; x=y; y=z; }
        if (x.id != first.id || y.id != second.id) { resetStroke(); return NONE; }
        double a = distance(first,x), b = distance(second,y);
        if (movedAt < 0 && Math.max(a,b) > startLength) movedAt = uptime;
        if (movedAt < 0) return NONE;
        if (uptime < movedAt || uptime - movedAt > ORIGINAL_TIME_LIMIT_MS) {
            resetStroke();
            return NONE;
        }
        if (a > length && firstFinish == null) firstFinish = x;
        if (b > length && secondFinish == null) secondFinish = y;
        if (firstFinish == null || secondFinish == null) return NONE;
        int out = classify(first, second, firstFinish, secondFinish);
        resetStroke();
        return out;
    }

    private static boolean usable(Pointer p) {
        return p != null && p.id >= 0 && Float.isFinite(p.x) && Float.isFinite(p.y);
    }
    private static double distance(Pointer a, Pointer b) {
        return Math.hypot(b.x-a.x,b.y-a.y);
    }
    private int hand(Pointer start, Pointer end) {
        double line = Math.atan2(end.y-start.y,end.x-start.x);
        double radial = Math.atan2(start.y-height/2,start.x-width/2);
        if (line == radial || Math.abs(line-radial) == Math.PI) return DIRECTION_UNKNOWN;
        if (radial > 0) return (line > radial || line < radial-Math.PI) ? DIRECTION_CW : DIRECTION_CCW;
        if (line <= 0 && line > radial) return DIRECTION_CW;
        if (line >= 0 && line-radial < Math.PI) return DIRECTION_CW;
        return DIRECTION_CCW;
    }
    private int classify(Pointer a, Pointer b, Pointer aEnd, Pointer bEnd) {
        int x=hand(a,aEnd), y=hand(b,bEnd);
        int combined=(x==y || x==DIRECTION_UNKNOWN) ? y : DIRECTION_UNKNOWN;
        double ax=aEnd.x-a.x, ay=aEnd.y-a.y, bx=bEnd.x-b.x, by=bEnd.y-b.y;
        double baseline = Math.atan2(a.y-b.y, a.x-b.x);
        double firstTravel = Math.atan2(ay,ax), secondTravel = Math.atan2(by,bx);
        double angleBetween = Math.abs(secondTravel-firstTravel);
        double relative = Math.abs(baseline-firstTravel);
        // Keep the factory filter (including its sweep bands), but also reject radial pinch and
        // same-direction pans across ±pi where the old raw angle difference may wrap.
        double normalizedRelative = Math.acos(Math.cos(relative));
        if (angleBetween < Math.PI/2 || ((relative > 2.6 && relative < 3.6) || relative < 1)
                || ax*bx+ay*by > 0 || normalizedRelative < 1 || normalizedRelative > 2.6) return NONE;
        return combined==DIRECTION_CW ? CLOCKWISE
                : combined==DIRECTION_CCW ? COUNTERCLOCKWISE : NONE;
    }

    public static int quarterTurnTarget(int actual, int direction) {
        if (actual < 0 || actual > 3 || (direction != CLOCKWISE && direction != COUNTERCLOCKWISE)) {
            return -1;
        }
        return (actual+direction+4)%4;
    }
}
