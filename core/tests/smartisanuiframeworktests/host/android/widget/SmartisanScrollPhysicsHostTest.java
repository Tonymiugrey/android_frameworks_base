/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package android.widget;

/** Host-side checks of the actual platform math source, requiring only a JDK. */
public final class SmartisanScrollPhysicsHostTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static double bezier(double time, double first, double second) {
        double inverse = 1.0 - time;
        return 3.0 * inverse * inverse * time * first
                + 3.0 * inverse * time * time * second + time * time * time;
    }

    // Independent double-precision inversion of the two original Bezier axes.
    private static double inverseBezier(double value, double first, double second) {
        double low = 0.0;
        double high = 1.0;
        for (int i = 0; i < 60; i++) {
            double middle = (low + high) / 2.0;
            if (bezier(middle, first, second) < value) low = middle;
            else high = middle;
        }
        return (low + high) / 2.0;
    }

    private static void checkTables() {
        for (int i = 0; i <= 100; i++) {
            double fraction = i / 100.0;
            double position = bezier(inverseBezier(fraction, 0.0935, 0.32330006), 0.55, 1.0);
            double time = bezier(inverseBezier(fraction, 0.55, 1.0), 0.0935, 0.32330006);
            check(Math.abs(SmartisanScrollPhysics.POSITION[i] - position) < 0.0001,
                    "Original spline position at " + i);
            check(Math.abs(SmartisanScrollPhysics.TIME[i] - time) < 0.0001,
                    "Original spline time at " + i);
            if (i > 0) {
                check(SmartisanScrollPhysics.POSITION[i] >= SmartisanScrollPhysics.POSITION[i - 1],
                        "Monotonic position at " + i);
                check(SmartisanScrollPhysics.TIME[i] >= SmartisanScrollPhysics.TIME[i - 1],
                        "Monotonic time at " + i);
            }
        }
    }

    private static void checkFlings() {
        float[] coefficients = {51890.2f, 142698.05f, 207560.8f};
        int[] speeds = {842, 1000, 2000, 4000, 8000, 16000, Integer.MAX_VALUE};
        for (float coefficient : coefficients) {
            double previous = -1;
            for (int speed : speeds) {
                double reference = 1.2 * 0.015 * coefficient * Math.pow(2.0,
                        1.5813953876495361 * Math.log(
                                0.35 * ((long) speed - 841) / (0.015 * coefficient)));
                double actual = SmartisanScrollPhysics.flingDistance(speed, 0.015f, coefficient);
                check(Math.abs(actual - reference) / reference < 0.00001,
                        "Original fling distance at " + speed);
                check(actual > previous, "Increasing distance at " + speed);
                check(actual == SmartisanScrollPhysics.flingDistance(-speed, 0.015f, coefficient),
                        "Direction symmetry at " + speed);
                int duration = SmartisanScrollPhysics.flingDuration(speed);
                int expected = (int) (1000.0 * Math.log(0.02 * speed + 0.02) / 2.16);
                check(Math.abs(duration - expected) <= 1, "Original duration at " + speed);
                previous = actual;
            }
        }
        int[] lowSpeeds = {0, 1, -1, 49, -49, 50, -50, 840, -840, 841, -841};
        for (int speed : lowSpeeds) {
            check(SmartisanScrollPhysics.flingDistance(speed, 0.015f, 142698.05f) == 0.0,
                    "Finite low-speed stop at " + speed);
            check(SmartisanScrollPhysics.flingDuration(speed) >= 0,
                    "Nonnegative low-speed duration at " + speed);
        }
        check(Double.isFinite(SmartisanScrollPhysics.flingDistance(
                Integer.MIN_VALUE, 0.015f, 142698.05f)), "Minimum integer velocity");
        check(SmartisanScrollPhysics.flingDuration(Integer.MIN_VALUE) > 0,
                "Minimum integer duration");
        for (float friction : new float[] {0, -1, Float.NaN, Float.POSITIVE_INFINITY}) {
            check(SmartisanScrollPhysics.flingDistance(4000, friction, 142698.05f) == 0.0,
                    "Invalid friction produces finite stop");
        }
    }

    public static void main(String[] args) {
        checkTables();
        checkFlings();
        System.out.println("Passed " + checks + " original spline/math checks");
    }
}
