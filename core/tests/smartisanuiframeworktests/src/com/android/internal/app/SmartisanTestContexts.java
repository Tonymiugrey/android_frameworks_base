/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import android.content.Context;
import android.content.res.Resources;
import android.view.ContextThemeWrapper;

import androidx.test.InstrumentationRegistry;

final class SmartisanTestContexts {
    @SuppressWarnings("deprecation")
    static Context withFlag(int flag, boolean enabled, int theme) {
        Context base = InstrumentationRegistry.getTargetContext();
        Resources original = base.getResources();
        Resources resources = new Resources(original.getAssets(), original.getDisplayMetrics(),
                original.getConfiguration()) {
            @Override
            public boolean getBoolean(int id) {
                return id == flag ? enabled : super.getBoolean(id);
            }
        };
        return new ContextThemeWrapper(base, theme) {
            @Override
            public Resources getResources() {
                return resources;
            }
        };
    }

    private SmartisanTestContexts() {}
}
