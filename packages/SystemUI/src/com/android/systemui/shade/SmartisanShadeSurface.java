/*
 * Copyright (C) 2019 The Android Open Source Project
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

package com.android.systemui.shade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.WindowManager;

import com.android.internal.graphics.drawable.BackgroundBlurDrawable;

import java.util.function.Consumer;

/** Draws the SOS glass and compositor blur only inside the revealed panel. */
public final class SmartisanShadeSurface extends View {
    private static final int PANEL_GLASS = 0xccfafafa;
    // Original SOS blur amount 2 / 5.5 of its 200px maximum at 1080px wide.
    private static final float BLUR_RADIUS_PER_PIXEL = (2f / 5.5f) * 200f / 1080f;

    private final Paint mGlass = new Paint();
    private final Consumer<Boolean> mBlurListener = enabled -> {
        mBlurEnabled = enabled;
        updateSurface();
    };
    private WindowManager mWindowManager;
    private BackgroundBlurDrawable mBlur;
    private boolean mBlurEnabled;
    private int mRevealHeight;
    private int mRevealedBottom;

    public SmartisanShadeSurface(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        mGlass.setColor(PANEL_GLASS);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getViewRootImpl() != null) {
            mBlur = getViewRootImpl().createBackgroundBlurDrawable();
            mBlur.setCallback(this);
            mBlur.setVisible(false, false);
        }
        mWindowManager = getContext().getSystemService(WindowManager.class);
        if (mWindowManager != null) {
            mWindowManager.addCrossWindowBlurEnabledListener(mBlurListener);
        }
        updateSurface();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mWindowManager != null) {
            mWindowManager.removeCrossWindowBlurEnabledListener(mBlurListener);
            mWindowManager = null;
        }
        if (mBlur != null) {
            mBlur.setVisible(false, false);
            mBlur.setCallback(null);
            mBlur = null;
        }
        mBlurEnabled = false;
        super.onDetachedFromWindow();
    }

    void setRevealHeight(int height) {
        if (mRevealHeight == height) return;
        mRevealHeight = height;
        updateSurface();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        updateSurface();
    }

    private void updateSurface() {
        mRevealedBottom = Math.min(getHeight(), mRevealHeight);
        setVisibility(mRevealHeight > 0 ? VISIBLE : INVISIBLE);
        if (mBlur != null) {
            float contentWidth = Math.min(getWidth(),
                    480 * getResources().getDisplayMetrics().density);
            mBlur.setBounds(0, 0, getWidth(), mRevealedBottom);
            mBlur.setBlurRadius(Math.round(contentWidth * BLUR_RADIUS_PER_PIXEL));
            mBlur.setVisible(mBlurEnabled && mRevealedBottom > 0 && getWidth() > 0, false);
        }
        invalidate();
    }

    @Override
    protected boolean verifyDrawable(Drawable drawable) {
        return drawable == mBlur || super.verifyDrawable(drawable);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mBlur != null && mBlur.isVisible()) {
            mBlur.draw(canvas);
        }
        canvas.drawRect(0, 0, getWidth(), mRevealedBottom, mGlass);
    }
}
