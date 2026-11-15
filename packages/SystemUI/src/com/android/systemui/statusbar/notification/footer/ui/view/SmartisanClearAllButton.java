/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.notification.footer.ui.view;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.util.MathUtils;
import android.util.TypedValue;
import android.view.WindowInsets;
import android.widget.ImageButton;

/** Fixed clear-all control for the SOS notification panel. */
public final class SmartisanClearAllButton extends ImageButton {
    private static final float CLOSE_HANDLE_HEIGHT_DP = 87f;

    private boolean mClearAvailable;
    private boolean mLandscapeWithCutout;
    private float mRevealFraction;

    public SmartisanClearAllButton(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** Receives the existing footer's clear policy. */
    public void setClearAvailable(boolean available) {
        mClearAvailable = available;
        updateVisibility();
    }

    /** Follows the last third of the native close-handle travel. */
    public void setPanelHeight(float height, float maxHeight) {
        float closeHandleHeight = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                CLOSE_HANDLE_HEIGHT_DP, getResources().getDisplayMetrics());
        mRevealFraction = height <= 0f ? 0f : MathUtils.saturate(
                1f - 3f * (maxHeight - height) / closeHandleHeight);
        setAlpha(mRevealFraction);
        setScaleX(mRevealFraction);
        setScaleY(mRevealFraction);
        updateVisibility();
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        updateCutout(insets);
        return super.onApplyWindowInsets(insets);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateCutout(getRootWindowInsets());
    }

    private void updateCutout(WindowInsets insets) {
        mLandscapeWithCutout = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE && insets != null
                && insets.getDisplayCutout() != null;
        updateVisibility();
    }

    private void updateVisibility() {
        boolean visible = mClearAvailable && !mLandscapeWithCutout && mRevealFraction > 0f;
        setVisibility(visible ? VISIBLE : INVISIBLE);
        setEnabled(visible);
    }
}
