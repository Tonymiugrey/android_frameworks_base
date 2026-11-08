/*
 * Copyright (C) 2026 Smartisan OS Modern
 * Licensed under the Apache License, Version 2.0.
 */
package android.widget;

/** Phone-mode spline and timing reconstructed from SOS 8.5.3 OverScroller. */
final class SmartisanScrollPhysics {
    static final float GRAVITY = 8000.0f;
    static final float[] POSITION = new float[101];
    static final float[] TIME = new float[101];

    // P2 is an independent constant in the original DEX, not the AOSP tension formula.
    private static final float P1 = 0.0935f;
    private static final float P2 = 0.32330006f;
    private static final float START_TENSION = 0.55f;

    static {
        float xMin = 0.0f;
        float yMin = 0.0f;
        for (int i = 0; i < 100; i++) {
            final float alpha = (float) i / 100;
            float xMax = 1.0f;
            float x;
            float coefficient;
            while (true) {
                x = xMin + (xMax - xMin) / 2.0f;
                coefficient = 3.0f * x * (1.0f - x);
                float position = coefficient * ((1.0f - x) * P1 + x * P2) + x * x * x;
                if (Math.abs(position - alpha) < 1E-5) break;
                if (position > alpha) xMax = x;
                else xMin = x;
            }
            POSITION[i] = coefficient * ((1.0f - x) * START_TENSION + x) + x * x * x;

            float yMax = 1.0f;
            float y;
            while (true) {
                y = yMin + (yMax - yMin) / 2.0f;
                coefficient = 3.0f * y * (1.0f - y);
                float position = coefficient * ((1.0f - y) * START_TENSION + y) + y * y * y;
                if (Math.abs(position - alpha) < 1E-5) break;
                if (position > alpha) yMax = y;
                else yMin = y;
            }
            TIME[i] = coefficient * ((1.0f - y) * P1 + y * P2) + y * y * y;
        }
        POSITION[100] = TIME[100] = 1.0f;
    }

    static double flingDistance(int velocity, float friction, float physicalCoefficient) {
        final long speed = Math.abs((long) velocity);
        final float denominator = friction * physicalCoefficient;
        // Original NaN distances below this threshold become zero when cast to int.
        if (speed <= 841 || !(denominator > 0) || !Float.isFinite(denominator)) {
            return 0.0;
        }
        final double deceleration = Math.log(0.35f * (float) (speed - 841) / denominator);
        return (1.2f * friction * physicalCoefficient)
                * Math.pow(2.0, 1.5813953876495361 * deceleration);
    }

    static int flingDuration(int velocity) {
        final float speed = (float) Math.abs((long) velocity);
        return Math.max(0, (int) (1000.0 * Math.log(0.02f * speed + 0.02f) / (double) 2.16f));
    }

    private SmartisanScrollPhysics() {}
}
