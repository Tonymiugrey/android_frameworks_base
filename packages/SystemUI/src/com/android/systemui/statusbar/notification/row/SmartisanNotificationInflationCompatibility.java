/* Copyright (C) 2026 Smartisan OS Modern. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.notification.row;

import android.content.Context;
import android.content.res.Resources;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.RemoteViews;

import androidx.annotation.Nullable;

import com.android.internal.R;

/** Allows paired SystemUI updates to load the initial SOS framework notification templates. */
public final class SmartisanNotificationInflationCompatibility implements LayoutInflater.Factory2 {
    private static final SmartisanNotificationInflationCompatibility INSTANCE =
            new SmartisanNotificationInflationCompatibility();

    @Nullable
    public static View createReplacement(String name, Context context, AttributeSet attrs) {
        if (!("View".equals(name) || "android.view.View".equals(name))) return null;
        if (!context.getResources().getBoolean(R.bool.config_smartisanNotificationTemplatesEnabled)) {
            return null;
        }
        int source = Resources.getAttributeSetSourceResId(attrs);
        if (source != R.layout.smartisan_notification_template_header
                && source != R.layout.smartisan_notification_template_group_header
                && source != R.layout.smartisan_notification_template_material_big_media) {
            return null;
        }
        // These trusted framework XML nodes are empty hit targets/separators. All attributes
        // apply to ImageView too, which is supported by the RemoteViews inflater.
        return new ImageView(context, attrs);
    }

    public static void install(RemoteViews views) {
        if (views != null && views.getLayoutInflaterFactory() == null) {
            views.setLayoutInflaterFactory(INSTANCE);
        }
    }

    @Override
    public View onCreateView(View parent, String name, Context context, AttributeSet attrs) {
        return createReplacement(name, context, attrs);
    }

    @Override
    public View onCreateView(String name, Context context, AttributeSet attrs) {
        return createReplacement(name, context, attrs);
    }

    private SmartisanNotificationInflationCompatibility() {}
}
