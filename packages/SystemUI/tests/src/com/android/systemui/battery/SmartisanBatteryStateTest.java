/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.battery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanBatteryStateTest {
    private SmartisanBatteryState state(int level, int style, boolean plugged, boolean charging,
            boolean charged, boolean save, boolean screen, boolean animation,
            boolean incompatible, boolean unknown) {
        return new SmartisanBatteryState(level, style, plugged, charging, charged,
                save, screen, animation, incompatible, unknown);
    }

    @Test
    public void numericalArtworkRetainsOriginalNamesAndMinimumLevel() {
        for (int level = 0; level <= 100; level++) {
            SmartisanBatteryState normal = state(level, 3, false, false, false,
                    false, true, true, false, false);
            assertEquals("smaritisan_stat_sys_battery_" + Math.max(1, level),
                    normal.getPercentDrawableName(false));
            assertEquals("colored_smaritisan_stat_sys_battery_" + Math.max(1, level),
                    normal.getPercentDrawableName(true));
            SmartisanBatteryState save = state(level, 3, false, false, false,
                    true, true, true, false, false);
            assertEquals("smaritisan_stat_sys_powersave_battery_" + Math.max(1, level),
                    save.getPercentDrawableName(true));
        }
    }

    @Test
    public void actualFullStatusTakesPriorityOverCharging() {
        SmartisanBatteryState full = state(100, 3, true, true, true,
                false, true, true, false, false);
        assertTrue(full.isFull());
        assertFalse(full.shouldAnimateCharging());
        assertEquals("stat_sys_battery_full", full.getPercentDrawableName(false));
        assertEquals("colored_stat_sys_battery_full", full.getPercentDrawableName(true));
        SmartisanBatteryState reportedFull = state(100, 3, false, false, true,
                false, true, true, false, false);
        assertTrue(reportedFull.isFull());
        assertFalse(reportedFull.shouldAnimateCharging());
        SmartisanBatteryState save = state(100, 3, true, true, true,
                true, true, true, false, false);
        assertEquals("stat_sys_battery_full", save.getPercentDrawableName(true));
        SmartisanBatteryState charging = state(100, 3, true, true, false,
                false, true, true, false, false);
        assertFalse(charging.isFull());
        assertTrue(charging.shouldAnimateCharging());
    }

    @Test
    public void animationRequiresVisiblePowerConditions() {
        for (int flags = 0; flags < 128; flags++) {
            boolean plugged = (flags & 1) != 0;
            boolean charging = (flags & 2) != 0;
            boolean charged = (flags & 4) != 0;
            boolean screen = (flags & 8) != 0;
            boolean animation = (flags & 16) != 0;
            boolean incompatible = (flags & 32) != 0;
            boolean unknown = (flags & 64) != 0;
            SmartisanBatteryState value = state(50, 0, plugged, charging, charged,
                    false, screen, animation, incompatible, unknown);
            assertEquals(plugged && charging && !charged && screen && animation
                    && !incompatible && !unknown, value.shouldAnimateCharging());
        }
    }

    @Test
    public void invalidLevelsAndOriginalStyleValuesAreNormalized() {
        assertEquals(0, state(-10, 0, false, false, false,
                false, true, true, false, false).getLevel());
        assertEquals(100, state(110, 0, false, false, false,
                false, true, true, false, false).getLevel());
        assertEquals(0, SmartisanBatteryState.normalizeStyle(-1));
        assertEquals(0, SmartisanBatteryState.normalizeStyle(2));
        assertEquals(1, SmartisanBatteryState.normalizeStyle(1));
        assertEquals(3, SmartisanBatteryState.normalizeStyle(3));
    }

    @Test
    public void snapshotsIncludeLifecycleAndChargeStatus() {
        SmartisanBatteryState first = state(25, 0, true, true, false,
                false, true, true, false, false);
        SmartisanBatteryState same = state(25, 0, true, true, false,
                false, true, true, false, false);
        SmartisanBatteryState screenOff = state(25, 0, true, true, false,
                false, false, true, false, false);
        assertEquals(first, same);
        assertEquals(first.hashCode(), same.hashCode());
        assertNotEquals(first, screenOff);
    }
}
