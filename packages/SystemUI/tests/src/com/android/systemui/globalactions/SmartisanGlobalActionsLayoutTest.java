/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;
import androidx.test.platform.app.InstrumentationRegistry;

import com.android.systemui.MultiListLayout.MultiListAdapter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.opensmartisanos.ui.widget.SmartisanShadowButton;

import java.util.concurrent.atomic.AtomicInteger;

/** Requires a device image with the matching Smartisan UI runtime and resource APK. */
@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanGlobalActionsLayoutTest {
    private final Context mContext =
            InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final AtomicInteger mCancelled = new AtomicInteger();
    private final AtomicInteger mCancelledActions = new AtomicInteger();

    private SmartisanGlobalActionsLayout panel(int rows) {
        SmartisanGlobalActionsLayout panel = new SmartisanGlobalActionsLayout(
                mContext, mCancelled::incrementAndGet, mCancelledActions::incrementAndGet);
        panel.setAdapter(new Actions(rows));
        panel.updateList();
        return panel;
    }

    @Test
    public void allActionsAndCancelArePresentInOrder() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanGlobalActionsLayout panel = panel(12);
            ViewGroup rows = panel.getListView();
            assertEquals(13, rows.getChildCount());
            for (int i = 0; i < 12; i++) {
                assertEquals("Action " + i, ((TextView) rows.getChildAt(i)).getText());
            }
            assertTrue(rows.getChildAt(12) instanceof SmartisanShadowButton);
            rows.getChildAt(12).performClick();
            assertEquals(1, mCancelled.get());
        });
    }

    @Test
    public void allRowsRetainOriginalSideMarginsAfterRefresh() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanGlobalActionsLayout panel = panel(3);
            panel.updateList();
            int margin = Math.round(12 * mContext.getResources().getDisplayMetrics().density);
            ViewGroup rows = panel.getListView();
            for (int i = 0; i < rows.getChildCount(); i++) {
                ViewGroup.MarginLayoutParams params =
                        (ViewGroup.MarginLayoutParams) rows.getChildAt(i).getLayoutParams();
                assertEquals(margin, params.leftMargin);
                assertEquals(margin, params.rightMargin);
            }
        });
    }

    @Test
    public void submenuCancelReturnsToMainBeforeClosing() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanGlobalActionsLayout panel = panel(3);
            panel.showSubmenu(new Rows(1), "Restart");
            assertEquals(2, panel.getListView().getChildCount());
            panel.getListView().getChildAt(1).performClick();
            assertEquals(4, panel.getListView().getChildCount());
            assertEquals(0, mCancelled.get());
            assertEquals(1, mCancelledActions.get());
            panel.getListView().getChildAt(3).performClick();
            assertEquals(1, mCancelled.get());
        });
    }

    @Test
    public void backStateAndRepeatedRefreshPreserveOneCancel() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanGlobalActionsLayout panel = panel(2);
            assertFalse(panel.showMainMenu());
            panel.showSubmenu(new Rows(4), "Users");
            panel.updateList();
            panel.updateList();
            assertEquals(5, panel.getListView().getChildCount());
            assertTrue(panel.showMainMenu());
            assertFalse(panel.showMainMenu());
            assertEquals(3, panel.getListView().getChildCount());
        });
    }

    @Test
    public void emptyMenuStillOffersCancel() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanGlobalActionsLayout panel = panel(0);
            assertEquals(1, panel.getListView().getChildCount());
            panel.getListView().getChildAt(0).performClick();
            assertEquals(1, mCancelled.get());
        });
    }

    @Test
    public void longListFitsAvailableHeight() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanGlobalActionsLayout panel = panel(20);
            panel.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST));
            assertTrue(panel.getMeasuredHeight() <= 600);
            assertEquals(21, panel.getListView().getChildCount());
        });
    }

    @Test
    public void repeatedActionCannotReplacePendingExitAction() {
        GlobalActionsDialogLite.ActionsDialogLite dialog =
                mock(GlobalActionsDialogLite.ActionsDialogLite.class);
        doCallRealMethod().when(dialog).dismissForAction(any(Runnable.class));
        dialog.dismissForAction(() -> { });
        dialog.dismissForAction(() -> { });
        verify(dialog, times(1)).dismiss();
    }

    @Test
    public void cancelClearsPendingAction() throws Exception {
        GlobalActionsDialogLite.ActionsDialogLite dialog =
                mock(GlobalActionsDialogLite.ActionsDialogLite.class);
        doCallRealMethod().when(dialog).dismissForAction(any(Runnable.class));
        doCallRealMethod().when(dialog).cancelPendingAction();
        dialog.dismissForAction(() -> { });
        java.lang.reflect.Field pending = GlobalActionsDialogLite.ActionsDialogLite.class
                .getDeclaredField("mPendingAction");
        pending.setAccessible(true);
        assertNotNull(pending.get(dialog));
        dialog.cancelPendingAction();
        assertNull(pending.get(dialog));
    }

    private class Rows extends BaseAdapter {
        private final int mCount;
        Rows(int count) { mCount = count; }
        @Override public int getCount() { return mCount; }
        @Override public Object getItem(int position) { return position; }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            TextView row = new TextView(mContext);
            row.setText("Action " + position);
            row.setMinimumHeight(48);
            return row;
        }
    }

    private class Actions extends MultiListAdapter {
        private final Rows mRows;
        Actions(int count) { mRows = new Rows(count); }
        @Override public int getCount() { return mRows.getCount(); }
        @Override public Object getItem(int position) { return mRows.getItem(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            return mRows.getView(position, convertView, parent);
        }
        @Override public int countSeparatedItems() { return 0; }
        @Override public int countListItems() { return getCount(); }
        @Override public void onClickItem(int position) { }
        @Override public boolean onLongClickItem(int position) { return false; }
        @Override public boolean shouldBeSeparated(int position) { return false; }
    }
}
