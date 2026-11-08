/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.phone;

import android.view.MotionEvent;

/** Observes a collapsed-shade tap without consuming the shade's touch stream. */
final class SmartisanStatusBarTapDetector {
    private final int mTouchSlop;
    private final long mLongPressTimeout;
    private boolean mCandidate;
    private float mDownX;
    private float mDownY;
    private long mDownTime;

    SmartisanStatusBarTapDetector(int touchSlop, long longPressTimeout) {
        mTouchSlop = touchSlop;
        mLongPressTimeout = longPressTimeout;
    }

    boolean onTouchEvent(MotionEvent event, boolean eligible) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mCandidate = eligible && event.getPointerCount() == 1;
                mDownX = event.getX();
                mDownY = event.getY();
                mDownTime = event.getEventTime();
                break;
            case MotionEvent.ACTION_MOVE:
                mCandidate &= eligible && withinSlop(event) && event.getPointerCount() == 1;
                break;
            case MotionEvent.ACTION_UP:
                final boolean tapped = mCandidate && eligible && withinSlop(event)
                        && event.getPointerCount() == 1
                        && event.getEventTime() - mDownTime < mLongPressTimeout;
                mCandidate = false;
                return tapped;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                mCandidate = false;
                break;
        }
        return false;
    }

    private boolean withinSlop(MotionEvent event) {
        return Math.abs(event.getX() - mDownX) <= mTouchSlop
                && Math.abs(event.getY() - mDownY) <= mTouchSlop;
    }
}
