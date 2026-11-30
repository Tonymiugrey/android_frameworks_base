package com.android.server.wm;

/** Passive one-finger capsule stroke; no touch target, client API or rotation authority. */
final class R1CueSwipe {
    private static final long MAX_UPTIME_MS = 750;
    private static final float AXIS_DOMINANCE = 1.25f;
    private static final float SLOP_DP = 12f;
    private static final float ESCAPE_DP_PER_SECOND = 500f;
    private static final float MAX_DP_PER_SECOND = 4_000f;
    private static final float MIN_FLING_TRAVEL_DP = 20f;
    private static final int HISTORY_COUNT = 12;

    enum Direction { LEFT, RIGHT, UP }
    enum Phase { DRAG, RETURN, DISMISS }
    record Offset(float x, float y) {
        static final Offset ZERO = new Offset(0, 0);
    }
    record Stroke(Phase phase, Direction direction, float position, float velocity) {}

    /** Raw display center and exact neutral capsule geometry, not the overlay strip. */
    record Area(float x, float y, float width, float height, int angle, float density) {
        float localX(float dx, float dy) {
            return switch (angle) {
                case 90 -> dy;
                case 180 -> -dx;
                case 270 -> -dy;
                default -> dx;
            };
        }
        float localY(float dx, float dy) {
            return switch (angle) {
                case 90 -> -dx;
                case 180 -> -dy;
                case 270 -> dx;
                default -> dy;
            };
        }
        Offset offset(Direction direction, float distance) {
            return vector(direction, distance, angle);
        }
        static Offset vector(Direction direction, float distance, int angle) {
            float u = direction == Direction.LEFT ? -distance
                    : direction == Direction.RIGHT ? distance : 0f;
            float v = direction == Direction.UP ? -distance : 0f;
            return switch (angle) {
                case 90 -> new Offset(-v, u);
                case 180 -> new Offset(-u, -v);
                case 270 -> new Offset(v, -u);
                default -> new Offset(u, v);
            };
        }
        boolean contains(float rawX, float rawY) {
            if (!Float.isFinite(rawX) || !Float.isFinite(rawY)
                    || !Float.isFinite(density) || density <= 0 || height <= 0 || width < height) {
                return false;
            }
            final float dx = rawX - x, dy = rawY - y, radius = height / 2;
            final float beyond = Math.max(0f, Math.abs(localX(dx, dy)) - (width / 2 - radius));
            final float v = localY(dx, dy);
            return beyond * beyond + v * v <= radius * radius;
        }
        float farEnough(Direction heading) {
            final float extent = heading == Direction.UP ? height : width;
            return Math.max(24f * density, Math.min(72f * density, 0.6f * extent));
        }
        float offscreen(Direction heading, float left, float top, float right, float bottom) {
            final Offset direction = offset(heading, 1f);
            final boolean side = angle == 90 || angle == 270;
            final float hx = (side ? height : width) / 2;
            final float hy = (side ? width : height) / 2;
            // The clip is the original anchored edge strip. Motion never expands that surface.
            final float edge = direction.x < 0 ? x + hx - left : direction.x > 0 ? right - x + hx
                    : direction.y < 0 ? y + hy - top : bottom - y + hy;
            return Math.max(0f, edge + density); // fully clear the original stroke outline
        }
    }

    /** Monotone Hermite transition, with the initial in-direction release speed when possible. */
    record Tween(float from, float to, long start, long duration, float slope, boolean automatic) {
        static Tween edge(float from, float to, long start, long ms) {
            return new Tween(from, to, start, ms, 0, true);
        }
        static Tween depart(float from, float to, float velocity, long start, float density) {
            final float gap = Math.max(0f, to - from);
            if (gap == 0) return new Tween(from, from, start, 1, 0, false);
            final float v = Math.max(0, velocity);
            long duration = Math.min(400L, Math.max(88L,
                    Math.round(1_800f * gap / Math.max(v, 650f * density))));
            // A shorter duration lets a short, fast terminal stroke retain its velocity without
            // making the cubic non-monotonic or visually pausing at the release point.
            if (v > 0) duration = Math.max(1L, Math.min(duration, (long) (3_000f * gap / v)));
            return make(from, to, velocity, start, duration);
        }
        static Tween returnToRest(float from, float velocity, long start, float density) {
            long duration = Math.min(220L, 140L + Math.round(Math.max(0f, from) / density));
            return make(from, 0, velocity, start, duration);
        }
        private static Tween make(float from, float to, float velocity, long start, long duration) {
            final float delta = to - from;
            final float slope = delta == 0 ? 0 : Math.max(0f,
                    Math.min(3f, velocity * duration / (1_000f * delta)));
            return new Tween(from, to, start, duration, slope, false);
        }
        boolean done(long uptime) { return uptime - start >= duration; }
        float value(long uptime) {
            final float t = Math.max(0f, Math.min(1f, (float) (uptime - start) / duration));
            if (automatic) {
                // The prototype uses cubic ease-out into the screen and ease-in out of it.
                final boolean entering = from > to;
                final float edgeFraction = entering ? 1f - t : t;
                final float travel = edgeFraction * edgeFraction * edgeFraction;
                return entering ? to + (from - to) * travel : from + (to - from) * travel;
            }
            final float f = t * t * (3f - 2f * t) + slope * t * (1f - t) * (1f - t);
            return from + (to - from) * Math.max(0f, Math.min(1f, f));
        }
    }

    private Object presentation;
    private Area area;
    private int pointer, device;
    private Direction direction;
    private float rawX, rawY, progress;
    private long downTime, lastEvent;
    private final long[] times = new long[HISTORY_COUNT];
    private final float[] xs = new float[HISTORY_COUNT], ys = new float[HISTORY_COUNT];
    private int samples, next;

    void cancel() {
        presentation = null;
        area = null;
        direction = null;
        progress = 0f;
        samples = next = 0;
    }

    void down(Object token, Area hitArea, int id, int deviceId, float x, float y, long uptime) {
        cancel();
        if (token == null || hitArea == null || !hitArea.contains(x, y)) return;
        presentation = token;
        area = hitArea;
        pointer = id;
        device = deviceId;
        rawX = x;
        rawY = y;
        downTime = lastEvent = uptime;
        addSample(uptime, 0f, 0f);
    }

    private void addSample(long time, float x, float y) {
        if (samples != 0 && times[(next + HISTORY_COUNT - 1) % HISTORY_COUNT] == time) {
            final int i = (next + HISTORY_COUNT - 1) % HISTORY_COUNT;
            xs[i] = x;
            ys[i] = y;
            return;
        }
        times[next] = time;
        xs[next] = x;
        ys[next] = y;
        next = (next + 1) % HISTORY_COUNT;
        samples = Math.min(HISTORY_COUNT, samples + 1);
    }

    private float projection(float x, float y) {
        return direction == Direction.LEFT ? -x : direction == Direction.RIGHT ? x : -y;
    }
    private float velocity(long time, float p) {
        // Timestamped movement includes event history; use a recent window and reject a
        // solitary near-UP jump or a stale sample after pausing.
        int anchor = -1;
        for (int age = 2; age <= samples; age++) {
            int i = (next + HISTORY_COUNT - age) % HISTORY_COUNT;
            long span = time - times[i];
            if (span > 84) break;
            if (span >= 16) anchor = i;
        }
        if (anchor < 0) return 0f;
        final float v = (p - projection(xs[anchor], ys[anchor])) * 1_000f / (time - times[anchor]);
        final float max = MAX_DP_PER_SECOND * area.density;
        return Math.max(-max, Math.min(max, v));
    }

    private Stroke abort() {
        final Stroke value = direction != null && progress > 0
                ? new Stroke(Phase.RETURN, direction, progress, 0) : null;
        cancel();
        return value;
    }

    Stroke sample(Object token, int id, int deviceId, float x, float y, long down,
            long event, boolean up) {
        if (presentation == null) return null;
        if (token != presentation || id != pointer || deviceId != device
                || down != downTime || event < lastEvent || event - downTime > MAX_UPTIME_MS
                || !Float.isFinite(x) || !Float.isFinite(y)) return abort();

        final float dx = area.localX(x - rawX, y - rawY), dy = area.localY(x - rawX, y - rawY);
        final float ax = Math.abs(dx), ay = Math.abs(dy), slop = SLOP_DP * area.density;
        if (!Float.isFinite(dx) || !Float.isFinite(dy)) return abort();
        lastEvent = event;
        addSample(event, dx, dy);
        if (direction == null) {
            if (Math.max(ax, ay) <= slop) {
                if (up) cancel();
                return null;
            }
            if (ax >= AXIS_DOMINANCE * ay) {
                direction = dx < 0 ? Direction.LEFT : Direction.RIGHT;
            } else if (ay >= AXIS_DOMINANCE * ax && dy < 0) {
                direction = Direction.UP;
            } else {
                // A decisive diagonal/down stroke never retroactively becomes an enabled axis.
                return abort();
            }
        }

        final float p = projection(dx, dy);
        progress = Math.max(0f, p - slop);
        if (!up) return new Stroke(Phase.DRAG, direction, progress, 0);
        final float v = velocity(event, p);
        final boolean distance = p >= area.farEnough(direction);
        final boolean fling = p >= MIN_FLING_TRAVEL_DP * area.density
                && v > ESCAPE_DP_PER_SECOND * area.density;
        final Stroke result = new Stroke(distance || fling ? Phase.DISMISS : Phase.RETURN,
                direction, progress, v);
        cancel();
        return result;
    }
}

