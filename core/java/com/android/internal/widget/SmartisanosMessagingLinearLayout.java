/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.RemoteViews;

/** Original text-message area, using the platform's newest-first overflow measurement. */
@RemoteViews.RemoteView
public class SmartisanosMessagingLinearLayout extends MessagingLinearLayout {
    private final int mMaximumHeight;

    public SmartisanosMessagingLinearLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        mMaximumHeight = Math.round(165f * context.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        int height = mode == MeasureSpec.UNSPECIFIED ? mMaximumHeight
                : Math.min(MeasureSpec.getSize(heightMeasureSpec), mMaximumHeight);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height,
                mode == MeasureSpec.UNSPECIFIED ? MeasureSpec.AT_MOST : mode));
    }
}
