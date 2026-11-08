/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Resources;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ListView;

import androidx.test.InstrumentationRegistry;
import androidx.test.annotation.UiThreadTest;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.internal.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanAlertDialogTest {
    @SuppressWarnings("deprecation")
    private Context context(boolean enabled) {
        Context base = InstrumentationRegistry.getTargetContext();
        Resources original = base.getResources();
        Resources resources = new Resources(original.getAssets(), original.getDisplayMetrics(),
                original.getConfiguration()) {
            @Override
            public boolean getBoolean(int id) {
                return id == R.bool.config_smartisanAlertDialogsEnabled
                        ? enabled : super.getBoolean(id);
            }
        };
        return new ContextThemeWrapper(base, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert) {
            @Override
            public Resources getResources() {
                return resources;
            }
        };
    }

    private AlertDialog inflate(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        dialog.create();
        return dialog;
    }

    @Test
    @UiThreadTest
    public void enabledUsesOriginalPresentation() {
        AlertDialog dialog = inflate(new AlertDialog.Builder(context(true))
                .setTitle("Title").setMessage("Message")
                .setPositiveButton("Confirm", null).setNegativeButton("Cancel", null));
        assertEquals("smartisanos", dialog.findViewById(R.id.parentPanel).getTag());
        assertEquals(View.VISIBLE, dialog.getButton(AlertDialog.BUTTON_POSITIVE).getVisibility());
        assertEquals(View.VISIBLE, dialog.getButton(AlertDialog.BUTTON_NEGATIVE).getVisibility());
        assertNotNull(dialog.getButton(AlertDialog.BUTTON_POSITIVE).getBackground());
    }

    @Test
    @UiThreadTest
    public void disabledUsesExistingPlatformLayout() {
        AlertDialog dialog = inflate(new AlertDialog.Builder(context(false)).setMessage("Message"));
        assertNotEquals("smartisanos", dialog.findViewById(R.id.parentPanel).getTag());
    }

    @Test
    @UiThreadTest
    public void titleIconRemainsVisible() {
        AlertDialog dialog = inflate(new AlertDialog.Builder(context(true))
                .setTitle("Title").setIcon(android.R.drawable.ic_dialog_info));
        assertEquals(View.VISIBLE, dialog.findViewById(android.R.id.icon).getVisibility());
    }

    @Test
    @UiThreadTest
    public void choiceAdapterAndSelectionRemainBound() {
        AlertDialog dialog = inflate(new AlertDialog.Builder(context(true))
                .setSingleChoiceItems(new String[] {"First", "Second"}, 1, null));
        ListView list = dialog.getListView();
        assertEquals(2, list.getAdapter().getCount());
        assertEquals(1, list.getCheckedItemPosition());
        assertTrue(list.getPaddingTop() >= 0);
        assertTrue(list.getPaddingBottom() >= 0);
    }

    @Test
    @UiThreadTest
    public void multiChoiceStateAndCallbackRemainBound() {
        AtomicInteger checkedPosition = new AtomicInteger(-1);
        boolean[] initial = {true, false};
        AlertDialog dialog = inflate(new AlertDialog.Builder(context(true))
                .setMultiChoiceItems(new String[] {"First", "Second"}, initial,
                        (window, position, checked) -> checkedPosition.set(checked ? position : -1)));
        ListView list = dialog.getListView();
        list.getAdapter().getView(0, null, list);
        list.getAdapter().getView(1, null, list);
        assertTrue(list.isItemChecked(0));
        assertFalse(list.isItemChecked(1));
        list.setItemChecked(1, true);
        list.performItemClick(list.getAdapter().getView(1, null, list), 1, 1);
        assertEquals(1, checkedPosition.get());
        assertTrue(initial[1]);
    }

    @Test
    @UiThreadTest
    public void customEditorKeepsInputMethodAccess() {
        Context context = context(true);
        EditText input = new EditText(context);
        input.setText("Draft");
        AlertDialog dialog = inflate(new AlertDialog.Builder(context).setView(input)
                .setPositiveButton("Confirm", null));
        assertSame(dialog.findViewById(R.id.custom), input.getParent());
        assertEquals(0, dialog.getWindow().getAttributes().flags
                & WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        assertEquals("Draft", input.getText().toString());
    }

    @Test
    public void positiveCallbackRunsOnceWithPlatformButtonId() {
        AtomicInteger calls = new AtomicInteger();
        AtomicInteger which = new AtomicInteger();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            AlertDialog dialog = inflate(new AlertDialog.Builder(context(true))
                    .setPositiveButton("Confirm", (window, id) -> {
                        calls.incrementAndGet();
                        which.set(id);
                    }));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        assertEquals(1, calls.get());
        assertEquals(AlertDialog.BUTTON_POSITIVE, which.get());
    }
}
