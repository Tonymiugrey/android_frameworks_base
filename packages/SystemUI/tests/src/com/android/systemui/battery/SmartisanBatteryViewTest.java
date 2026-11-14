/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.battery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;
import androidx.test.platform.app.InstrumentationRegistry;

import com.android.systemui.res.R;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Uses matching SystemUI resources and an isolated context for the product switch. */
@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanBatteryViewTest {
    private final Context mBaseContext =
            InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final Context mContext = withProductSwitch(mBaseContext, true);

    private Context withProductSwitch(Context base, boolean enabled) {
        Resources original = base.getResources();
        Resources resources = new Resources(original.getAssets(), original.getDisplayMetrics(),
                original.getConfiguration()) {
            @Override
            public boolean getBoolean(int id) {
                return id == R.bool.config_smartisanStatusBar ? enabled : super.getBoolean(id);
            }
        };
        return new ContextWrapper(base) {
            @Override
            public Resources getResources() {
                return resources;
            }
        };
    }

    private SmartisanBatteryState state(int style, boolean plugged, boolean charging,
            boolean full, boolean unknown) {
        return new SmartisanBatteryState(full ? 100 : 50, style, plugged, charging,
                full, false, true, true, false, unknown);
    }

    @Test
    public void disabledProductSwitchUsesLegacyViewTree() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanBatteryView view = new SmartisanBatteryView(
                    withProductSwitch(mBaseContext, false), null);
            assertFalse(view.isSmartisanStyle());
            assertNull(view.getGraphicBatteryView());
            assertTrue(view.getChildCount() > 0);
        });
    }

    @Test
    public void originalGraphicAndNumericFacesSwitchWithoutLegacyChildren() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanBatteryView view = new SmartisanBatteryView(mContext, null);
            assertTrue(view.isSmartisanStyle());
            assertEquals(1, view.getChildCount());
            view.onBatteryStateChanged(state(0, false, false, false, false));
            assertEquals(View.VISIBLE, view.getGraphicBatteryView().getVisibility());
            assertEquals(View.GONE, view.findViewById(
                    R.id.smartisan_original_battery_numeric).getVisibility());
            view.onBatteryStateChanged(state(3, false, false, false, false));
            assertEquals(View.GONE, view.getGraphicBatteryView().getVisibility());
            assertEquals(View.VISIBLE, view.findViewById(
                    R.id.smartisan_original_battery_numeric).getVisibility());
        });
    }

    @Test
    public void explicitColoredArtworkSurvivesDarkHostTint() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanBatteryView view = new SmartisanBatteryView(mContext, null);
            view.onBatteryStateChanged(state(3, false, false, false, false));
            view.setColorIcon(true);
            view.updateColors(Color.BLACK, Color.WHITE, Color.BLACK);
            BitmapDrawable actual = (BitmapDrawable) view.getNumericLevelView().getDrawable();
            BitmapDrawable expected = (BitmapDrawable) mContext.getDrawable(
                    R.drawable.smartisan_original_colored_smaritisan_stat_sys_battery_50);
            assertTrue(actual.getBitmap().sameAs(expected.getBitmap()));
        });
    }

    @Test
    public void reportedFullAndUnknownStatesUseTheirOwnPresentation() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SmartisanBatteryView view = new SmartisanBatteryView(mContext, null);
            view.onBatteryStateChanged(state(3, false, false, true, false));
            BitmapDrawable actual = (BitmapDrawable) view.getNumericLevelView().getDrawable();
            BitmapDrawable expected = (BitmapDrawable) mContext.getDrawable(
                    R.drawable.smartisan_original_stat_sys_battery_full);
            assertTrue(actual.getBitmap().sameAs(expected.getBitmap()));
            view.onBatteryStateChanged(state(3, true, true, false, false));
            assertFalse(view.isNumericAnimationRunning());
            assertEquals(0f, view.getNumericBackgroundView().getAlpha(), 0f);
            view.onBatteryStateChanged(state(3, true, true, false, true));
            assertEquals(0f, view.getNumericBackgroundView().getAlpha(), 0f);
            assertEquals(View.VISIBLE, view.getGraphicBatteryView().getVisibility());
            assertEquals(mContext.getString(R.string.accessibility_battery_unknown),
                    view.getContentDescription());
        });
    }
}
