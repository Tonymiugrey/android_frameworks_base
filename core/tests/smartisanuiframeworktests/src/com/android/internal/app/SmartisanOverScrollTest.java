/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ListView;
import android.widget.ScrollView;

import androidx.test.InstrumentationRegistry;
import androidx.test.annotation.UiThreadTest;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.ActivityTestRule;

import com.android.internal.R;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;

@RunWith(AndroidJUnit4.class)
public class SmartisanOverScrollTest {
    @Rule
    public ActivityTestRule<SmartisanScrollTestActivity> activityRule =
            new ActivityTestRule<>(SmartisanScrollTestActivity.class, false, false);

    private Context context(boolean enabled) {
        return SmartisanTestContexts.withFlag(R.bool.config_smartisanScrollPhysicsEnabled, enabled,
                android.R.style.Theme_DeviceDefault_Light);
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static void motion(View view, long downTime, long elapsed, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(downTime, downTime + elapsed, action, x, y, 0);
        try {
            assertTrue(view.onTouchEvent(event));
        } finally {
            event.recycle();
        }
    }

    private ScrollView vertical(boolean enabled, int height, int contentHeight) {
        Context context = context(enabled);
        ScrollView view = new ScrollView(context);
        view.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        view.addView(new View(context), new FrameLayout.LayoutParams(200, contentHeight));
        layout(view, 200, height);
        return view;
    }

    @Test
    @UiThreadTest
    public void viewResistsBothAxesAndPreservesReturningMotion() {
        ProbeView view = new ProbeView(context(true));
        view.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        assertFalse(view.overScrollBy(0, -100, 0, -30, 0, 1000, 0, 100, true));
        assertEquals(-51, view.y);
        assertFalse(view.overScrollBy(-100, 0, -30, 0, 1000, 0, 100, 0, true));
        assertEquals(-51, view.x);
        view.overScrollBy(0, 50, 0, -30, 0, 1000, 0, 100, true);
        assertEquals(20, view.y);
        view.overScrollBy(0, -100, 0, -30, 0, 1000, 0, 100, false);
        assertEquals(-100, view.y);
    }

    @Test
    @UiThreadTest
    public void disabledProfileAndOverscrollPolicyRemainEffective() {
        ProbeView nativeView = new ProbeView(context(false));
        nativeView.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        assertTrue(nativeView.overScrollBy(0, -100, 0, -30, 0, 1000, 0, 100, true));
        assertEquals(-100, nativeView.y);
        ProbeView view = new ProbeView(context(true));
        view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        view.overScrollBy(0, -100, 0, 0, 0, 1000, 0, 100, true);
        assertEquals(0, view.y);
        view.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        view.contentSize = 100;
        view.overScrollBy(0, -100, 0, 0, 0, 0, 0, 100, true);
        assertEquals(0, view.y);
    }

    @Test
    @UiThreadTest
    public void coordinateOverflowClampsAndReportsTheLimit() {
        ProbeView view = new ProbeView(context(true));
        view.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        assertTrue(view.overScrollBy(0, 100, 0, Integer.MAX_VALUE - 10,
                0, Integer.MAX_VALUE, 0, 1000, true));
        assertEquals(Integer.MAX_VALUE, view.y);
    }

    @Test
    @UiThreadTest
    public void verticalDistanceTracksLayoutHeight() {
        ScrollView view = vertical(true, 100, 1000);
        long down = SystemClock.uptimeMillis();
        motion(view, down, 0, MotionEvent.ACTION_DOWN, 50, 50);
        motion(view, down, 16, MotionEvent.ACTION_MOVE, 50, 500);
        assertEquals(-100, view.getScrollY());
        motion(view, down, 32, MotionEvent.ACTION_CANCEL, 50, 500);
        layout(view, 200, 200);
        down += 64;
        motion(view, down, 0, MotionEvent.ACTION_DOWN, 50, 50);
        motion(view, down, 16, MotionEvent.ACTION_MOVE, 50, 500);
        assertEquals(-200, view.getScrollY());
        motion(view, down, 32, MotionEvent.ACTION_CANCEL, 50, 500);
    }

    @Test
    @UiThreadTest
    public void nativeVerticalContainerRetainsItsConfiguredExcursion() {
        ScrollView view = vertical(false, 100, 1000);
        long down = SystemClock.uptimeMillis();
        motion(view, down, 0, MotionEvent.ACTION_DOWN, 50, 50);
        motion(view, down, 16, MotionEvent.ACTION_MOVE, 50, 500);
        assertEquals(0, view.getScrollY());
        motion(view, down, 32, MotionEvent.ACTION_CANCEL, 50, 500);
    }

    @Test
    @UiThreadTest
    public void verticalEdgeEffectConsumesNoExtraDistance() {
        ScrollView view = vertical(true, 100, 1000);
        assertEquals(0.0f, view.mEdgeGlowTop.onPullDistance(0.2f, 0.5f), 0.0f);
        assertEquals(0.0f, view.mEdgeGlowTop.getDistance(), 0.0f);
        assertTrue(view.mEdgeGlowTop.isFinished());
    }

    @Test
    @UiThreadTest
    public void horizontalGlowDoesNotConsumeTheReturnDrag() {
        Context context = context(true);
        HorizontalScrollView view = new HorizontalScrollView(context);
        view.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        view.addView(new View(context), new FrameLayout.LayoutParams(1000, 200));
        layout(view, 100, 200);
        long down = SystemClock.uptimeMillis();
        motion(view, down, 0, MotionEvent.ACTION_DOWN, 50, 50);
        motion(view, down, 16, MotionEvent.ACTION_MOVE, 500, 50);
        assertEquals(-100, view.getScrollX());
        motion(view, down, 32, MotionEvent.ACTION_MOVE, 450, 50);
        assertEquals(-50, view.getScrollX());
        motion(view, down, 48, MotionEvent.ACTION_CANCEL, 450, 50);
    }

    private void verifyVerticalReturn(int action) {
        ScrollView view = vertical(true, 100, 1000);
        long frameTime = AnimationUtils.currentAnimationTimeMillis() + 1;
        AnimationUtils.lockAnimationClock(frameTime);
        try {
            long down = SystemClock.uptimeMillis();
            motion(view, down, 0, MotionEvent.ACTION_DOWN, 50, 50);
            motion(view, down, 16, MotionEvent.ACTION_MOVE, 50, 100);
            int pulled = view.getScrollY();
            assertTrue(pulled < 0);
            motion(view, down, 32, action, 50, 120);
            AnimationUtils.lockAnimationClock(frameTime + 16);
            view.computeScroll();
            assertTrue(view.getScrollY() > pulled);
            assertTrue(view.getScrollY() <= 0);
        } finally {
            AnimationUtils.unlockAnimationClock();
        }
    }

    @Test
    @UiThreadTest
    public void outwardFingerReleaseStartsAnInwardReturn() {
        verifyVerticalReturn(MotionEvent.ACTION_UP);
    }

    @Test
    @UiThreadTest
    public void cancelledDragStartsAnInwardReturn() {
        verifyVerticalReturn(MotionEvent.ACTION_CANCEL);
    }

    private void verifyAttachedListReturn(int action) {
        SmartisanScrollTestActivity activity = activityRule.launchActivity(null);
        AtomicInteger scroll = new AtomicInteger();
        AtomicInteger clicks = new AtomicInteger();
        ListView[] holder = new ListView[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = SmartisanTestContexts.withFlag(
                    R.bool.config_smartisanScrollPhysicsEnabled, true,
                    android.R.style.Theme_DeviceDefault_Light);
            ListView view = new ListView(context);
            String[] rows = new String[40];
            for (int i = 0; i < rows.length; i++) rows[i] = "Item " + i;
            view.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_list_item_1, rows));
            view.setOnItemClickListener((parent, child, position, id) -> clicks.incrementAndGet());
            FrameLayout frame = new FrameLayout(activity);
            frame.addView(view, new FrameLayout.LayoutParams(200, 100));
            activity.setContentView(frame);
            layout(view, 200, 100);
            holder[0] = view;
            long down = SystemClock.uptimeMillis();
            motion(view, down, 0, MotionEvent.ACTION_DOWN, 50, 50);
            motion(view, down, 16, MotionEvent.ACTION_MOVE, 50, 500);
            assertEquals(-100, view.getScrollY());
            motion(view, down, 32, action, 50, 500);
            assertFalse(view.isPressed());
            scroll.set(view.getScrollY());
        });
        long deadline = SystemClock.uptimeMillis() + 3000;
        while (scroll.get() != 0 && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(16);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                    () -> scroll.set(holder[0].getScrollY()));
        }
        assertEquals(0, scroll.get());
        assertEquals(0, clicks.get());
    }

    @Test
    public void attachedListReleaseReturnsAndClearsPress() {
        verifyAttachedListReturn(MotionEvent.ACTION_UP);
    }

    @Test
    public void attachedListCancelReturnsAndClearsPress() {
        verifyAttachedListReturn(MotionEvent.ACTION_CANCEL);
    }

    private static final class ProbeView extends View {
        int x;
        int y;
        int contentSize = 1000;

        ProbeView(Context context) {
            super(context);
        }

        @Override
        protected boolean overScrollBy(int dx, int dy, int sx, int sy, int rx, int ry,
                int mx, int my, boolean touch) {
            return super.overScrollBy(dx, dy, sx, sy, rx, ry, mx, my, touch);
        }

        @Override
        protected int computeHorizontalScrollRange() { return contentSize; }

        @Override
        protected int computeHorizontalScrollExtent() { return 100; }

        @Override
        protected int computeVerticalScrollRange() { return contentSize; }

        @Override
        protected int computeVerticalScrollExtent() { return 100; }

        @Override
        protected void onOverScrolled(int scrollX, int scrollY, boolean clampX, boolean clampY) {
            x = scrollX;
            y = scrollY;
        }
    }
}
