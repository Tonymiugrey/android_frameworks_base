/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.RemotableViewMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import com.android.internal.util.ContrastColorUtil;

/** Applies the original media custom-content foreground after its child has been attached. */
@RemoteViews.RemoteView
public class SmartisanosNotificationCustomContentLayout extends LinearLayout {
    public SmartisanosNotificationCustomContentLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @RemotableViewMethod
    public void setCustomTextColor(int color) {
        applyCustomTextColor(this, color);
    }

    private static void applyCustomTextColor(View view, int color) {
        if (view instanceof TextView text) {
            text.setText(ContrastColorUtil.clearColorSpans(text.getText()));
            text.setTextColor(color);
        } else if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                applyCustomTextColor(group.getChildAt(i), color);
            }
        }
    }
}
