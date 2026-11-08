/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Resources;
import android.hardware.SensorManager;
import android.view.ContextThemeWrapper;
import android.view.ViewConfiguration;
import android.view.animation.AnimationUtils;
import android.widget.OverScroller;

import androidx.test.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.internal.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanOverScrollerTest {
    private long startTime;

    @Before
    public void freezeClock() {
        startTime = AnimationUtils.currentAnimationTimeMillis() + 1;
        AnimationUtils.lockAnimationClock(startTime);
    }

    @After
    public void releaseClock() {
        AnimationUtils.unlockAnimationClock();
    }

    private void advance(long elapsed) {
        AnimationUtils.lockAnimationClock(startTime + elapsed);
    }

    @SuppressWarnings("deprecation")
    private Context context(boolean enabled) {
        Context base = InstrumentationRegistry.getTargetContext();
        Resources original = base.getResources();
        Resources resources = new Resources(original.getAssets(), original.getDisplayMetrics(),
                original.getConfiguration()) {
            @Override
            public boolean getBoolean(int id) {
                return id == R.bool.config_smartisanScrollPhysicsEnabled
                        ? enabled : super.getBoolean(id);
            }
        };
        return new ContextThemeWrapper(base, android.R.style.Theme_DeviceDefault_Light) {
            @Override
            public Resources getResources() {
                return resources;
            }
        };
    }

    private double expectedDistance(Context context, int velocity, boolean smartisan) {
        float ppi = context.getResources().getDisplayMetrics().density * 160.0f;
        float physical = SensorManager.GRAVITY_EARTH * 39.37f * ppi * 0.84f;
        float friction = ViewConfiguration.getScrollFriction();
        if (smartisan) {
            double deceleration = Math.log(0.35f * (Math.abs(velocity) - 841)
                    / (friction * physical));
            return (1.2f * friction * physical)
                    * Math.pow(2.0, 1.5813953876495361 * deceleration);
        }
        float rate = (float) (Math.log(0.78) / Math.log(0.9));
        return friction * physical * Math.exp(rate / (rate - 1.0)
                * Math.log(0.35f * Math.abs(velocity) / (friction * physical)));
    }

    @Test
    public void standardEntryUsesOriginalDistanceAndDuration() {
        Context context = context(true);
        OverScroller scroller = new OverScroller(context);
        scroller.fling(0, 0, 0, 8000, -100000, 100000, -100000, 100000);
        assertEquals((int) expectedDistance(context, 8000, true), scroller.getFinalY());
        int duration = (int) (1000.0 * Math.log(0.02f * 8000 + 0.02f) / (double) 2.16f);
        assertEquals(duration, scroller.getDuration());
    }

    @Test
    public void disabledProfileRetainsNativeDistance() {
        Context context = context(false);
        OverScroller scroller = new OverScroller(context);
        scroller.fling(0, 0, 0, 8000, -100000, 100000, -100000, 100000);
        assertEquals((int) expectedDistance(context, 8000, false), scroller.getFinalY());
        scroller.abortAnimation();
        assertTrue(scroller.springBack(0, 100, 0, 0, 0, 0));
        assertEquals(316, scroller.getDuration());
        advance(158);
        scroller.computeScrollOffset();
        assertEquals(50, scroller.getCurrY());
    }

    @Test
    public void lowSpeedAndZeroAxisStayFinite() {
        for (int velocity : new int[] {0, 1, -1, 49, -49, 50, -50, 840, -840, 841, -841}) {
            freezeClock();
            OverScroller scroller = new OverScroller(context(true));
            scroller.fling(10, 10, 0, velocity, 0, 1000, 0, 1000);
            assertEquals(10, scroller.getFinalY());
            advance(16);
            scroller.computeScrollOffset();
            assertTrue(Float.isFinite(scroller.getCurrVelocity()));
            advance(5000);
            scroller.computeScrollOffset();
            assertTrue(scroller.isFinished());
        }
    }

    @Test
    public void coordinateLimitDoesNotReverseFling() {
        OverScroller scroller = new OverScroller(context(true));
        scroller.fling(0, Integer.MAX_VALUE - 100, 0, Integer.MAX_VALUE,
                0, 0, 0, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, scroller.getFinalY());
        scroller.abortAnimation();
        scroller.fling(0, Integer.MIN_VALUE + 100, 0, Integer.MIN_VALUE,
                0, 0, Integer.MIN_VALUE, 0);
        assertEquals(Integer.MIN_VALUE, scroller.getFinalY());
        advance(5000);
        scroller.computeScrollOffset();
        assertTrue(Float.isFinite(scroller.getCurrVelocity()));
    }

    @Test
    public void springbackUsesOriginalQuarticReturn() {
        OverScroller scroller = new OverScroller(context(true));
        assertTrue(scroller.springBack(0, 100, 0, 0, 0, 0));
        assertEquals(158, scroller.getDuration());
        advance(79);
        scroller.computeScrollOffset();
        assertEquals(6, scroller.getCurrY());
        assertTrue(Float.isFinite(scroller.getCurrVelocity()));
        advance(159);
        scroller.computeScrollOffset();
        assertEquals(0, scroller.getCurrY());
        assertTrue(scroller.isFinished());
    }

    @Test
    public void boundaryTransitionReturnsToTheBoundary() {
        OverScroller scroller = new OverScroller(context(true));
        scroller.fling(0, 0, 0, 8000, 0, 0, 0, 200, 0, 200);
        int maximum = 0;
        for (int elapsed = 16; elapsed <= 10000 && !scroller.isFinished(); elapsed += 16) {
            advance(elapsed);
            scroller.computeScrollOffset();
            maximum = Math.max(maximum, scroller.getCurrY());
            assertTrue(Float.isFinite(scroller.getCurrVelocity()));
        }
        assertTrue(maximum > 200);
        assertEquals(200, scroller.getCurrY());
        assertTrue(scroller.isFinished());
    }

    @Test
    public void reversalAndAbortKeepStandardContracts() {
        Context context = context(true);
        OverScroller scroller = new OverScroller(context);
        scroller.fling(0, 0, 0, 8000, -100000, 100000, -100000, 100000);
        advance(100);
        scroller.computeScrollOffset();
        int current = scroller.getCurrY();
        scroller.fling(0, current, 0, -4000, -100000, 100000, -100000, 100000);
        assertEquals(current - (int) expectedDistance(context, 4000, true), scroller.getFinalY());
        scroller.abortAnimation();
        assertTrue(scroller.isFinished());
        assertFalse(scroller.computeScrollOffset());
        assertEquals(scroller.getFinalY(), scroller.getCurrY());
    }

    @Test
    public void sameDirectionFlingAccumulatesVelocity() {
        Context context = context(true);
        OverScroller scroller = new OverScroller(context);
        scroller.fling(0, 0, 0, 4000, -100000, 100000, -100000, 100000);
        advance(100);
        scroller.computeScrollOffset();
        int current = scroller.getCurrY();
        int combined = (int) (4000 + scroller.getCurrVelocity());
        scroller.fling(0, current, 0, 4000, -100000, 100000, -100000, 100000);
        assertEquals(current + (int) expectedDistance(context, combined, true),
                scroller.getFinalY());
    }

    @Test
    public void ordinaryScrollStillUsesTheCallerInterpolator() {
        OverScroller scroller = new OverScroller(context(true), input -> input);
        scroller.startScroll(0, 0, 100, 200, 1000);
        advance(250);
        scroller.computeScrollOffset();
        assertEquals(25, scroller.getCurrX());
        assertEquals(50, scroller.getCurrY());
    }
}
