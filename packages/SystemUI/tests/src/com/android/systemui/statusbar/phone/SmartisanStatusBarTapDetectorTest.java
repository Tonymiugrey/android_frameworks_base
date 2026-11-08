/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.phone;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanStatusBarTapDetectorTest {
    private final SmartisanStatusBarTapDetector mDetector =
            new SmartisanStatusBarTapDetector(10, 500);

    private boolean event(int action, long time, float x, float y, boolean eligible) {
        MotionEvent event = MotionEvent.obtain(0, time, action, x, y, 0);
        try {
            return mDetector.onTouchEvent(event, eligible);
        } finally {
            event.recycle();
        }
    }

    @Test
    public void tapFiresOnceOnRelease() {
        assertFalse(event(MotionEvent.ACTION_DOWN, 0, 40, 10, true));
        assertTrue(event(MotionEvent.ACTION_UP, 80, 40, 10, true));
        assertFalse(event(MotionEvent.ACTION_UP, 90, 40, 10, true));
    }

    @Test
    public void swipeReturningToStartStillDoesNotTap() {
        event(MotionEvent.ACTION_DOWN, 0, 40, 10, true);
        event(MotionEvent.ACTION_MOVE, 20, 40, 30, true);
        assertFalse(event(MotionEvent.ACTION_UP, 80, 40, 10, true));
    }

    @Test
    public void longPressAndCancelDoNotTap() {
        event(MotionEvent.ACTION_DOWN, 0, 40, 10, true);
        assertFalse(event(MotionEvent.ACTION_UP, 500, 40, 10, true));
        event(MotionEvent.ACTION_DOWN, 600, 40, 10, true);
        event(MotionEvent.ACTION_CANCEL, 620, 40, 10, true);
        assertFalse(event(MotionEvent.ACTION_UP, 650, 40, 10, true));
    }

    @Test
    public void secondPointerCancelsCandidate() {
        event(MotionEvent.ACTION_DOWN, 0, 40, 10, true);
        event(MotionEvent.ACTION_POINTER_DOWN, 20, 40, 10, true);
        assertFalse(event(MotionEvent.ACTION_UP, 80, 40, 10, true));
    }

    @Test
    public void expandedOrDisabledShadeDoesNotTap() {
        event(MotionEvent.ACTION_DOWN, 0, 40, 10, false);
        assertFalse(event(MotionEvent.ACTION_UP, 80, 40, 10, true));
        event(MotionEvent.ACTION_DOWN, 100, 40, 10, true);
        assertFalse(event(MotionEvent.ACTION_UP, 180, 40, 10, false));
    }

    @Test
    public void nextGestureRecoversAfterCancel() {
        event(MotionEvent.ACTION_DOWN, 0, 40, 10, true);
        event(MotionEvent.ACTION_CANCEL, 10, 40, 10, true);
        event(MotionEvent.ACTION_DOWN, 20, 40, 10, true);
        assertTrue(event(MotionEvent.ACTION_UP, 90, 45, 12, true));
    }
}
