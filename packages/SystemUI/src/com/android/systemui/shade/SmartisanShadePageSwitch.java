/*
 * Copyright (C) 2026 OpenSmartisanOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade;

import android.content.Context;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.widget.FrameLayout;

import com.android.systemui.res.R;

/** Follows the shade's bottom edge, including the original handle's shadow underlap. */
public final class SmartisanShadePageSwitch extends FrameLayout {
    private static final float SHADOW_UNDERLAP_DP = 15;

    private View mHandle;
    private View mNotifications;
    private View mQuickSettings;
    private float mExpansionFraction;

    public SmartisanShadePageSwitch(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClipChildren(false);
        setClipToPadding(false);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mHandle = requireViewById(R.id.smartisan_shade_page_switch_container);
        mNotifications = requireViewById(R.id.smartisan_shade_notifications_button);
        mQuickSettings = requireViewById(R.id.smartisan_shade_quick_settings_button);
        setQuickSettingsSelected(false);
    }

    void setOnPageSelected(Runnable showNotifications, Runnable showQuickSettings) {
        mNotifications.setOnClickListener(v -> showNotifications.run());
        mQuickSettings.setOnClickListener(v -> showQuickSettings.run());
    }

    void setQuickSettingsSelected(boolean selected) {
        mNotifications.setSelected(!selected);
        mQuickSettings.setSelected(selected);
    }

    void setShadeExpansion(float expansionFraction, boolean available) {
        mExpansionFraction = expansionFraction;
        setVisibility(available && expansionFraction > 0 ? VISIBLE : GONE);
        updateHandlePosition();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        updateHandlePosition();
    }

    private void updateHandlePosition() {
        if (mHandle == null) return;
        float shadow = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                SHADOW_UNDERLAP_DP, getResources().getDisplayMetrics());
        // The legacy shade's max expanded height can shrink to fit a short notification list.
        // The handle still ends at the physical screen edge when that shade is fully open.
        float expandedBottom = getHeight() * mExpansionFraction;
        mHandle.setTranslationY(expandedBottom - mHandle.getLayoutParams().height + shadow);
    }
}
