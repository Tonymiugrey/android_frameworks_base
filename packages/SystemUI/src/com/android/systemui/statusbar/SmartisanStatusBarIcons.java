/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar;

import android.util.SparseIntArray;

import com.android.systemui.res.R;

/** Original R2 glyphs for system-owned status icons with matching Android 15 states. */
final class SmartisanStatusBarIcons {
    private static final SparseIntArray DRAWABLES = new SparseIntArray();

    static {
        DRAWABLES.put(R.drawable.stat_sys_alarm, R.drawable.smartisan_stat_sys_alarm);
        DRAWABLES.put(R.drawable.stat_sys_cast, R.drawable.smartisan_stat_sys_cast);
        DRAWABLES.put(R.drawable.stat_sys_data_bluetooth_connected, R.drawable.smartisan_stat_sys_data_bluetooth_connected);
        DRAWABLES.put(R.drawable.stat_sys_data_saver, R.drawable.smartisan_stat_sys_data_saver);
        DRAWABLES.put(R.drawable.stat_sys_dnd, R.drawable.smartisan_stat_sys_dnd);
        DRAWABLES.put(R.drawable.stat_sys_hotspot, R.drawable.smartisan_stat_sys_hotspot);
        DRAWABLES.put(R.drawable.stat_sys_ringer_silent, R.drawable.smartisan_stat_sys_ringer_silent);
        DRAWABLES.put(R.drawable.stat_sys_ringer_vibrate, R.drawable.smartisan_stat_sys_ringer_vibrate);
        DRAWABLES.put(R.drawable.stat_sys_rotate_landscape, R.drawable.smartisan_stat_sys_rotate_landscape);
        DRAWABLES.put(R.drawable.stat_sys_rotate_portrait, R.drawable.smartisan_stat_sys_rotate_portrait);
        DRAWABLES.put(R.drawable.stat_sys_tty_mode, R.drawable.smartisan_stat_sys_tty_mode);
    }

    private SmartisanStatusBarIcons() {}

    static int resolve(int resourceId) {
        return DRAWABLES.get(resourceId, 0);
    }
}
