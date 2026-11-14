/*
 * Copyright (C) 2026 The Open Smartisan OS Project
 * Copyright (C) 2026 Smartisan OS Modern
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package com.android.internal.widget;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.RemotableViewMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RemoteViews;

import com.android.internal.R;

/** Equal-width SOS action cells with A15 action and cancellation contracts. @hide */
@RemoteViews.RemoteView
public final class SmartisanosNotificationActionListLayout extends NotificationActionListLayout {
    private static final int DIVIDER_WIDTH = 2;
    private boolean mEmphasized;

    public SmartisanosNotificationActionListLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        GradientDrawable divider = new GradientDrawable();
        divider.setColor(0x14000000);
        divider.setSize(DIVIDER_WIDTH, 1);
        setDividerDrawable(divider);
        setShowDividers(SHOW_DIVIDER_MIDDLE);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (mEmphasized) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int count = 0;
        for (int i = 0; i < getChildCount(); i++) {
            if (getChildAt(i).getVisibility() != GONE) {
                count++;
            }
        }
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int available = Math.max(0, width - getPaddingLeft() - getPaddingRight()
                - Math.max(0, count - 1) * DIVIDER_WIDTH);
        int cellWidth = count == 0 ? 0 : available / count;
        int height = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            child.measure(MeasureSpec.makeMeasureSpec(
                            Math.max(0, cellWidth - lp.leftMargin - lp.rightMargin),
                            MeasureSpec.EXACTLY),
                    getChildMeasureSpec(heightMeasureSpec, getPaddingTop() + getPaddingBottom()
                            + lp.topMargin + lp.bottomMargin, lp.height));
            height = Math.max(height, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(Math.max(getSuggestedMinimumHeight(),
                        height + getPaddingTop() + getPaddingBottom()), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (mEmphasized) {
            super.onLayout(changed, left, top, right, bottom);
            return;
        }
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int x = rtl ? right - left - getPaddingRight() : getPaddingLeft();
        int contentHeight = bottom - top - getPaddingTop() - getPaddingBottom();
        boolean first = true;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            int divider = first ? 0 : DIVIDER_WIDTH;
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            int y = getPaddingTop() + (contentHeight - child.getMeasuredHeight()) / 2
                    + lp.topMargin - lp.bottomMargin;
            if (rtl) {
                x -= divider + lp.rightMargin;
                child.layout(x - child.getMeasuredWidth(), y, x, y + child.getMeasuredHeight());
                x -= child.getMeasuredWidth() + lp.leftMargin;
            } else {
                x += divider + lp.leftMargin;
                child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
                x += child.getMeasuredWidth() + lp.rightMargin;
            }
            first = false;
        }
    }

    @Override
    @RemotableViewMethod
    public void setEmphasizedMode(boolean emphasized) {
        mEmphasized = emphasized;
        super.setEmphasizedMode(emphasized);
        setShowDividers(emphasized ? SHOW_DIVIDER_NONE : SHOW_DIVIDER_MIDDLE);
        if (!emphasized) {
            setMinimumHeight(0);
            ViewGroup.LayoutParams lp = getLayoutParams();
            lp.height = Math.round(48 * getResources().getDisplayMetrics().density);
            setLayoutParams(lp);
        }
    }

    @Override
    public int getExtraMeasureHeight() {
        if (!mEmphasized) {
            return 0;
        }
        int regularHeight = getResources().getDimensionPixelSize(
                R.dimen.notification_action_list_height);
        int nativeHeight = Math.round(48 * getResources().getDisplayMetrics().density);
        return super.getExtraMeasureHeight() + Math.max(0, regularHeight - nativeHeight);
    }
}
