/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManagerGlobal;
import android.view.animation.AnimationUtils;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.ScrollView;

import androidx.test.annotation.UiThreadTest;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.internal.R;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SmartisanStatusBarScrollTest {
    private Context context(boolean enabled) {
        return SmartisanTestContexts.withFlag(
                R.bool.config_smartisanStatusBarScrollToTopEnabled, enabled,
                android.R.style.Theme_DeviceDefault_Light);
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    @Test
    @UiThreadTest
    public void scrollViewReturnsToTopAndPreservesHorizontalOffset() {
        ScrollView view = new ScrollView(context(true)) {
            @Override public boolean isShown() { return true; }
            @Override public int getWindowVisibility() { return VISIBLE; }
        };
        view.addView(new View(view.getContext()), new FrameLayout.LayoutParams(400, 2000));
        layout(view, 200, 200);
        view.scrollTo(17, 700);
        final int horizontalOffset = view.getScrollX();
        view.dispatchOnStatusBarClick();
        try {
            AnimationUtils.lockAnimationClock(SystemClock.uptimeMillis() + 1000);
            view.computeScroll();
            assertEquals(0, view.getScrollY());
            assertEquals(horizontalOffset, view.getScrollX());
        } finally {
            AnimationUtils.unlockAnimationClock();
        }
    }

    @Test
    @UiThreadTest
    public void distantListUsesOriginalPixelTail() {
        ProbeList view = new ProbeList(context(true));
        view.position(100, 80);
        view.dispatchOnStatusBarClick();
        assertEquals(20, view.selection);
        assertEquals(0, view.smoothTarget);
    }

    @Test
    @UiThreadTest
    public void nearListDoesNotJumpBeforeAnimating() {
        ProbeList view = new ProbeList(context(true));
        view.position(4, 80);
        view.dispatchOnStatusBarClick();
        assertEquals(-1, view.selection);
        assertEquals(0, view.smoothTarget);
    }

    @Test
    @UiThreadTest
    public void listWithoutMeasuredRowUsesTwentyRowTail() {
        ProbeList view = new ProbeList(context(true));
        view.position(100, 0);
        view.dispatchOnStatusBarClick();
        assertEquals(20, view.selection);
    }

    @Test
    @UiThreadTest
    public void disabledProfileAndContainerOptOutDoNotScroll() {
        ProbeList nativeView = new ProbeList(context(false));
        nativeView.position(100, 80);
        nativeView.dispatchOnStatusBarClick();
        assertEquals(-1, nativeView.smoothTarget);
        ProbeList disabled = new ProbeList(context(true));
        assertTrue(disabled.getScrollToTopEnable());
        disabled.setScrollToTopEnable(false);
        assertFalse(disabled.getScrollToTopEnable());
        disabled.dispatchOnStatusBarClick();
        assertEquals(-1, disabled.smoothTarget);
    }

    @Test
    @UiThreadTest
    public void clippedAndHiddenListsDoNotScroll() {
        ProbeList view = new ProbeList(context(true));
        view.fullyVisible = false;
        view.dispatchOnStatusBarClick();
        assertEquals(-1, view.smoothTarget);
        view.fullyVisible = true;
        view.setVisibility(View.INVISIBLE);
        view.dispatchOnStatusBarClick();
        assertEquals(-1, view.smoothTarget);
    }

    @Test
    @UiThreadTest
    public void viewGroupTraversesChildrenOnlyOnEnabledDevice() {
        for (boolean enabled : new boolean[] {false, true}) {
            FrameLayout group = new FrameLayout(context(enabled)) {
                @Override public boolean isShown() { return true; }
            };
            ProbeList child = new ProbeList(group.getContext());
            group.addView(child);
            group.dispatchOnStatusBarClick();
            assertEquals(enabled ? 0 : -1, child.smoothTarget);
        }
    }

    @Test
    public void appWithoutStatusBarPermissionCannotDispatchSystemEvent() throws Exception {
        try {
            WindowManagerGlobal.getWindowManagerService().dispatchOnStatusBarClick(0);
            fail("An ordinary application must not dispatch status-bar taps");
        } catch (SecurityException expected) {
            // This test APK does not request STATUS_BAR, including on enabled devices.
        }
    }

    private static final class ProbeList extends ListView {
        int selection = -1;
        int smoothTarget = -1;
        boolean fullyVisible = true;
        private View mFirst;

        ProbeList(Context context) {
            super(context);
            SmartisanStatusBarScrollTest.layout(this, 200, 200);
            selection = -1;
        }

        void position(int position, int rowHeight) {
            try {
                java.lang.reflect.Field field = AdapterView.class.getDeclaredField("mFirstPosition");
                field.setAccessible(true);
                field.setInt(this, position);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            mFirst = new View(getContext());
            mFirst.layout(0, 0, 200, rowHeight);
        }

        @Override public boolean isShown() { return getVisibility() == VISIBLE; }
        @Override public int getWindowVisibility() { return VISIBLE; }
        @Override public boolean getGlobalVisibleRect(Rect rect, Point offset) {
            rect.set(0, 0, getWidth(), fullyVisible ? getHeight() : getHeight() / 2);
            return true;
        }
        @Override public View getChildAt(int index) {
            return index == 0 && mFirst != null ? mFirst : super.getChildAt(index);
        }
        @Override public void setSelection(int position) { selection = position; }
        @Override public void smoothScrollToPosition(int position) { smoothTarget = position; }
    }
}
