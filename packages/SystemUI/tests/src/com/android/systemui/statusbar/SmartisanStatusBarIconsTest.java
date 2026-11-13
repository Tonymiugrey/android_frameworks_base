/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.systemui.res.R;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanStatusBarIconsTest {
    @Test
    public void matchingSystemStatesUseOriginalGlyphs() {
        int[][] mappings = {
                {R.drawable.stat_sys_alarm, R.drawable.smartisan_stat_sys_alarm},
                {R.drawable.stat_sys_cast, R.drawable.smartisan_stat_sys_cast},
                {R.drawable.stat_sys_data_bluetooth_connected,
                        R.drawable.smartisan_stat_sys_data_bluetooth_connected},
                {R.drawable.stat_sys_data_saver, R.drawable.smartisan_stat_sys_data_saver},
                {R.drawable.stat_sys_dnd, R.drawable.smartisan_stat_sys_dnd},
                {R.drawable.stat_sys_hotspot, R.drawable.smartisan_stat_sys_hotspot},
                {R.drawable.stat_sys_ringer_silent, R.drawable.smartisan_stat_sys_ringer_silent},
                {R.drawable.stat_sys_ringer_vibrate, R.drawable.smartisan_stat_sys_ringer_vibrate},
                {R.drawable.stat_sys_rotate_landscape, R.drawable.smartisan_stat_sys_rotate_landscape},
                {R.drawable.stat_sys_rotate_portrait, R.drawable.smartisan_stat_sys_rotate_portrait},
                {R.drawable.stat_sys_tty_mode, R.drawable.smartisan_stat_sys_tty_mode},
        };
        for (int[] mapping : mappings) {
            assertEquals(mapping[1], SmartisanStatusBarIcons.resolve(mapping[0]));
        }
    }

    @Test
    public void otherSystemStatesRetainTheirExistingGlyphs() {
        assertEquals(0, SmartisanStatusBarIcons.resolve(R.drawable.stat_sys_alarm_dim));
        assertEquals(0, SmartisanStatusBarIcons.resolve(R.drawable.stat_sys_sensors_off));
        assertEquals(0, SmartisanStatusBarIcons.resolve(0));
    }
}
