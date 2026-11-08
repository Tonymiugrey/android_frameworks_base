/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package android.view;

/** Original SOS ViewSmtEx outward drag resistance, shared by both axes. */
final class SmartisanOverScroll {
    static long position(int delta, int scroll, int range, int maximum, boolean touch) {
        final boolean outward = (scroll >= range && delta >= 0) || (scroll <= 0 && delta <= 0);
        if (!touch || !outward) {
            return (long) scroll + delta;
        }

        final long distance = scroll > 0 ? (long) scroll - range : -(long) scroll;
        final int resistedDelta;
        if (distance < maximum * 0.5) {
            resistedDelta = (int) ((float) maximum / (distance * 12 + maximum) * delta);
        } else if (distance < maximum * 0.67) {
            resistedDelta = (int) ((float) maximum / (distance * 20 + maximum) * delta);
        } else if (Math.abs((long) delta) > 20) {
            resistedDelta = delta > 0 ? 1 : -1;
        } else {
            resistedDelta = 0;
        }
        return (long) scroll + resistedDelta;
    }

    private SmartisanOverScroll() {}
}
