/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package android.view;

public final class SmartisanOverScrollHostTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void position(long expected, int delta, int scroll, int range, int maximum,
            boolean touch) {
        check(expected == SmartisanOverScroll.position(delta, scroll, range, maximum, touch),
                "Position from " + scroll + " by " + delta);
    }

    public static void main(String[] args) {
        position(-51, -100, -30, 1000, 100, true);
        position(-63, -100, -49, 1000, 100, true);
        position(-59, -100, -50, 1000, 100, true);
        position(-73, -100, -66, 1000, 100, true);
        position(-68, -100, -67, 1000, 100, true);
        position(-67, -20, -67, 1000, 100, true);
        position(-68, -21, -67, 1000, 100, true);
        position(70, 100, -30, 1000, 100, true);
        position(-130, -100, -30, 1000, 100, false);
        position(-100, -200, 100, 1000, 100, true);
        position(4294967294L, Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, 1000, true);
        position(-2147483649L, Integer.MIN_VALUE, Integer.MIN_VALUE, 0, 1000, true);
        for (int maximum : new int[] {1, 2, 99, 100, 1000, 1000000}) {
            for (int percent = 0; percent <= 100; percent++) {
                int distance = (int) ((long) maximum * percent / 100);
                for (int magnitude = 0; magnitude <= 400; magnitude++) {
                    long top = SmartisanOverScroll.position(-magnitude, -distance,
                            1000, maximum, true);
                    long bottom = SmartisanOverScroll.position(magnitude, 1000 + distance,
                            1000, maximum, true);
                    check(bottom - 1000 == -top, "Both axes/edges use symmetric resistance");
                    check(top <= -distance && top >= -(long) distance - magnitude,
                            "Outward motion preserves direction and reduces displacement");
                    position(-(long) distance - magnitude, -magnitude, -distance,
                            1000, maximum, false);
                    position(-(long) distance + magnitude, magnitude, -distance,
                            1000, maximum, true);
                }
            }
        }
        System.out.println("Passed " + checks + " original overscroll checks");
    }
}
