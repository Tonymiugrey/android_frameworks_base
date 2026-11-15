/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.notification.stack;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.Path;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.android.systemui.res.R;

/** Original nine-patch footer and its bottom-only outline. */
public final class SmartisanNotificationTailView extends View {
    private static final int OUTLINE_INSET_PX = 18;
    private final Path mOutlinePath = new Path();
    private final ViewOutlineProvider mExpandedOutline = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            if (getWidth() <= OUTLINE_INSET_PX * 2 || getHeight() <= OUTLINE_INSET_PX) {
                outline.setEmpty();
                return;
            }
            float radius = getResources().getDimension(R.dimen.smartisan_notification_corner_radius);
            mOutlinePath.reset();
            mOutlinePath.addRoundRect(OUTLINE_INSET_PX, 0, getWidth() - OUTLINE_INSET_PX,
                    getHeight() - OUTLINE_INSET_PX,
                    new float[] {0, 0, 0, 0, radius, radius, radius, radius}, Path.Direction.CW);
            outline.setPath(mOutlinePath);
            outline.setAlpha(.3f);
        }
    };

    public SmartisanNotificationTailView(Context context) {
        super(context);
        setBackgroundResource(R.drawable.smartisan_notification_child_tail_material_bg);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setExpanded(false);
    }

    public void setExpanded(boolean expanded) {
        setOutlineProvider(expanded ? mExpandedOutline : null);
        invalidateOutline();
    }
}
